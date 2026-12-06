import SwiftUI
import MapKit
import Photos
import Observation
import PhotoMapCore

/// Window-owned state survives compact/regular navigation changes.
@MainActor
@Observable
final class MapSession {
    enum Phase: Equatable { case idle, loading, ready, permissionRequired, failed }

    let library = PhotoLibraryService.shared
    let location = MapLocationService()
    var displayMode = AppSettings.shared.defaultDisplayMode {
        didSet {
            guard oldValue != displayMode else { return }
            AppSettings.shared.defaultDisplayMode = displayMode
            if oldValue == .heatmap { cameraPosition = .region(currentRegion) }
            invalidateResults()
        }
    }
    var options: MapOptions {
        get { AppSettings.shared.mapOptions }
        set { AppSettings.shared.mapOptions = newValue }
    }
    var coordinateSystem: MapCoordinateSystem {
        get { AppSettings.shared.mapCoordinateSystem }
        set { AppSettings.shared.mapCoordinateSystem = newValue }
    }
    var selectedYear = AppSettings.shared.defaultSelectedYear {
        didSet {
            guard oldValue != selectedYear else { return }
            isShowingPreviousYear = hasQueryResult || isShowingPreviousYear
            resultContext = nil
            hasQueryResult = false
            requestQuery()
        }
    }
    var cameraPosition: MapCameraPosition = .automatic
    var currentRegion = MKCoordinateRegion(
        center: CLLocationCoordinate2D(latitude: 35.8617, longitude: 104.1954),
        span: MKCoordinateSpan(latitudeDelta: 60, longitudeDelta: 60)
    )
    var presentation: MapPresentation?
    private(set) var phase: Phase = .idle
    private(set) var clusters: [MapCluster] = []
    private(set) var visiblePhotoCount = 0
    private(set) var resultRevision: UInt64 = 0
    private(set) var isQuerying = false
    private(set) var queryFailed = false
    private(set) var hasQueryResult = false
    private(set) var isShowingPreviousYear = false
    private(set) var yearPresentationRevision: UInt64 = 0
    private(set) var availableYears: [Int] = []

    var displayedPhotoCount: Int? {
        hasQueryResult || isShowingPreviousYear ? visiblePhotoCount : nil
    }

    private struct ResultContext {
        let region: MKCoordinateRegion
        let year: Int?
        let indexVersion: UInt64
        let coordinateSystem: MapCoordinateSystem
    }

    @ObservationIgnored private var resultContext: ResultContext?
    @ObservationIgnored private var viewportSize: CGSize = .zero
    @ObservationIgnored private var queryTask: Task<Void, Never>?
    @ObservationIgnored private var generation: UInt64 = 0
    @ObservationIgnored private var didRequestAuthorization = false
    @ObservationIgnored private var didSetInitialCamera = false
    @ObservationIgnored private var isActivating = false
    @ObservationIgnored private var isActive = false

    /// The representable writes a settled heatmap region through this binding.
    var heatmapRegion: MKCoordinateRegion {
        get { currentRegion }
        set {
            guard displayMode == .heatmap else { return }
            guard !Self.sameRegion(currentRegion, newValue) else { return }
            currentRegion = newValue
            cameraPosition = .region(newValue)
            requestQuery()
        }
    }

    func activate() async {
        isActive = true
        displayMode = AppSettings.shared.defaultDisplayMode
        guard !isActivating else { return }
        isActivating = true
        defer { isActivating = false }

        if !didRequestAuthorization {
            phase = .loading
            didRequestAuthorization = true
            _ = await library.requestAuthorization()
        } else {
            await library.refreshAuthorization()
        }
        guard !Task.isCancelled else { return }
        guard hasAuthorization else {
            phase = .permissionRequired
            clearResults()
            return
        }
        // The shared service owns freshness and deduplication, including access-scope changes.
        if phase != .ready { phase = .loading }
        await library.loadPhotoIndex()
        guard !Task.isCancelled else { return }
        guard hasAuthorization else {
            phase = .permissionRequired
            clearResults()
            return
        }
        guard library.errorMessage == nil else {
            phase = .failed
            return
        }
        if !didSetInitialCamera {
            if let region = await library.initialRegion(year: selectedYear, coordinateSystem: coordinateSystem) {
                guard !Task.isCancelled else { return }
                currentRegion = region
                cameraPosition = .region(region)
            }
            didSetInitialCamera = true
        }
        phase = .ready
        refreshAvailableYears()
        requestQuery(immediate: true)
    }

    func pause() {
        isActive = false
        location.cancel()
        if isShowingPreviousYear { clearResults() } else { cancelQuery() }
    }

    func retry() async {
        await activate()
    }

    func indexDidChange() {
        refreshAvailableYears()
        // Downloading an iCloud resource can update the index while its detail is open.
        invalidateResults()
    }

    func authorizationDidChange() {
        guard !hasAuthorization else { return }
        phase = .permissionRequired
        presentation = nil
        clearResults()
    }

    func applySettings() {
        displayMode = AppSettings.shared.defaultDisplayMode
        refreshAvailableYears()
    }

    func coordinateSystemDidChange(from previous: MapCoordinateSystem) {
        guard previous != coordinateSystem else { return }
        let center = currentRegion.center
        if let original = GeographicCoordinate(latitude: center.latitude, longitude: center.longitude) {
            let converted = original.converted(from: previous, to: coordinateSystem)
            currentRegion.center = CLLocationCoordinate2D(latitude: converted.latitude, longitude: converted.longitude)
            cameraPosition = .region(currentRegion)
        }
        invalidateResults()
    }

    func fitPhotos(animated: Bool = true) async {
        guard hasQueryResult, hasAuthorization else { return }
        let year = selectedYear
        let system = coordinateSystem
        let indexVersion = library.indexVersion
        guard let region = await library.initialRegion(year: year, coordinateSystem: system),
              hasQueryResult, hasAuthorization, selectedYear == year,
              coordinateSystem == system, library.indexVersion == indexVersion else { return }
        moveCamera(to: region, animated: animated)
    }

    func locateUser(animated: Bool) {
        location.request { [weak self] coordinate in
            guard let self, let original = GeographicCoordinate(latitude: coordinate.latitude, longitude: coordinate.longitude) else { return }
            let displayed = original.converted(from: .wgs84, to: coordinateSystem)
            moveCamera(to: MKCoordinateRegion(center: CLLocationCoordinate2D(latitude: displayed.latitude, longitude: displayed.longitude),
                span: MKCoordinateSpan(latitudeDelta: 0.012, longitudeDelta: 0.012)), animated: animated)
        }
    }

    private func moveCamera(to region: MKCoordinateRegion, animated: Bool) {
        withAnimation(animated ? .smooth(duration: 0.55) : nil) {
            currentRegion = region
            cameraPosition = .region(region)
        }
        requestQuery(immediate: true)
    }

    func viewportDidChange(_ size: CGSize) {
        guard size.width > 0, size.height > 0, viewportSize != size else { return }
        viewportSize = size
        requestQuery()
    }

    func cameraDidSettle(_ region: MKCoordinateRegion, camera: MapCamera) {
        guard !Self.sameRegion(currentRegion, region) else { return }
        currentRegion = region
        // Preserve pitch and heading when the navigation shell is rebuilt.
        cameraPosition = .camera(camera)
        requestQuery()
    }

    func select(_ cluster: MapCluster) -> MapPresentation? {
        guard !isShowingPreviousYear, hasAuthorization else { return nil }
        guard hasQueryResult, let context = resultContext,
              context.year == selectedYear, context.indexVersion == library.indexVersion,
              context.coordinateSystem == coordinateSystem, clusters.contains(cluster) else {
            requestQuery(immediate: true)
            return nil
        }
        let selection: MapPresentation
        if cluster.count > 1 {
            selection = .cluster(ClusterSelection(
                cluster: cluster, region: context.region, year: context.year,
                indexVersion: context.indexVersion, coordinateSystem: context.coordinateSystem
            ))
        } else if let location = library.location(for: cluster.representativeID) {
            selection = .photo(location)
        } else { return nil }
        presentation = selection
        return selection
    }

    func requestQuery(immediate: Bool = false) {
        cancelQuery()
        guard isActive, phase == .ready, hasAuthorization, viewportSize.width > 0,
              viewportSize.height > 0 else { return }
        let requestGeneration = generation
        let region = currentRegion
        let year = selectedYear
        let mode = displayMode
        let coordinateSystem = self.coordinateSystem
        let size = viewportSize
        let indexVersion = library.indexVersion
        isQuerying = true
        queryFailed = false
        queryTask = Task { [weak self] in
            do {
                if !immediate { try await Task.sleep(for: .milliseconds(150)) }
                guard let self else { return }
                let result = try await library.query(in: region, year: year, viewportSize: size, mode: mode,
                    coordinateSystem: coordinateSystem)
                try Task.checkCancellation()
                guard generation == requestGeneration, library.indexVersion == indexVersion,
                      self.coordinateSystem == coordinateSystem, selectedYear == year,
                      displayMode == mode, hasAuthorization else { return }
                if isShowingPreviousYear { yearPresentationRevision &+= 1 }
                isShowingPreviousYear = false
                // Publish context and markers in the same uninterrupted main-actor turn.
                resultContext = ResultContext(region: region, year: year, indexVersion: indexVersion,
                    coordinateSystem: coordinateSystem)
                clusters = result.clusters
                visiblePhotoCount = result.totalCount
                resultRevision = result.revision
                hasQueryResult = true
                isQuerying = false
            } catch is CancellationError {
                // A newer request or a scene transition owns the next result.
            } catch {
                guard let self, generation == requestGeneration, !Task.isCancelled else { return }
                if isShowingPreviousYear { clearResults() }
                queryFailed = true
                isQuerying = false
            }
        }
    }

    private var hasAuthorization: Bool {
        library.authorizationStatus == .authorized || library.authorizationStatus == .limited
    }

    private func refreshAvailableYears() {
        let current = Calendar.current.component(.year, from: Date())
        guard let start = AppSettings.shared.customStartYear ?? library.photosEarliestYear,
              start <= current else {
            availableYears = []
            return
        }
        availableYears = Array((start...current).reversed())
    }

    private func invalidateResults() {
        clearResults()
        requestQuery()
    }

    private func clearResults() {
        cancelQuery()
        resultContext = nil
        clusters = []
        visiblePhotoCount = 0
        hasQueryResult = false
        isShowingPreviousYear = false
        queryFailed = false
    }

    private func cancelQuery() {
        generation &+= 1
        queryTask?.cancel()
        queryTask = nil
        isQuerying = false
    }

    private static func sameRegion(_ lhs: MKCoordinateRegion, _ rhs: MKCoordinateRegion) -> Bool {
        abs(lhs.center.latitude - rhs.center.latitude) < 0.0000001 &&
        abs(lhs.center.longitude - rhs.center.longitude) < 0.0000001 &&
        abs(lhs.span.latitudeDelta - rhs.span.latitudeDelta) < 0.0000001 &&
        abs(lhs.span.longitudeDelta - rhs.span.longitudeDelta) < 0.0000001
    }
}

struct ClusterSelection: Identifiable {
    let cluster: MapCluster
    let region: MKCoordinateRegion
    let year: Int?
    let indexVersion: UInt64
    let coordinateSystem: MapCoordinateSystem
    var id: String { cluster.id }
}

enum MapPresentation: Identifiable {
    case photo(PhotoLocation)
    case cluster(ClusterSelection)

    var id: String {
        switch self {
        case .photo(let location): "photo:\(location.id)"
        case .cluster(let selection): "cluster:\(selection.id)"
        }
    }
}
