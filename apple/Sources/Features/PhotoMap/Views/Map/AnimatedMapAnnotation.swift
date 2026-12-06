import SwiftUI
import MapKit
import PhotoMapCore

struct PresentedMapCluster: Identifiable {
    let cluster: MapCluster
    let mode: MapDisplayMode
    var removalTime: ContinuousClock.Instant?
    enum Identity: Hashable {
        case asset(MapDisplayMode, String)
        case cell(MapDisplayMode, String, representative: String?)
    }

    var id: Identity {
        if cluster.count == 1 { return .asset(mode, cluster.representativeID) }
        return .cell(mode, cluster.id, representative: mode == .photo ? cluster.representativeID : nil)
    }
}

struct MapClusterDisplaySnapshot: Equatable {
    let clusters: [MapCluster]
    let mode: MapDisplayMode
    let reduceMotion: Bool
    let yearPresentationRevision: UInt64
}

struct AnimatedMapAnnotation: View {
    let entry: PresentedMapCluster
    let indexVersion: UInt64
    let thumbnails: PhotoThumbnailStore
    @State private var appeared = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let visible = appeared && entry.removalTime == nil
        Group {
            if entry.mode == .photo {
                LightweightPhotoAnnotation(assetID: entry.cluster.representativeID, count: entry.cluster.count,
                    indexVersion: indexVersion, thumbnails: thumbnails)
            } else {
                NativeClusterMarker(count: entry.cluster.count).frame(width: 48, height: 56)
            }
        }
        .opacity(visible ? 1 : 0)
        .scaleEffect(reduceMotion || visible ? 1 : 0.94, anchor: .bottom)
        .animation(.easeOut(duration: reduceMotion ? 0.15 : 0.2), value: visible)
        .onAppear { appeared = true }
    }
}

#if os(iOS)
private struct NativeClusterMarker: UIViewRepresentable {
    let count: Int
    func makeUIView(context: Context) -> MKMarkerAnnotationView {
        let view = MKMarkerAnnotationView(annotation: MKPointAnnotation(), reuseIdentifier: nil)
        view.isUserInteractionEnabled = false
        return view
    }
    func updateUIView(_ view: MKMarkerAnnotationView, context: Context) { configure(view) }
    private func configure(_ view: MKMarkerAnnotationView) {
        view.markerTintColor = .systemRed
        view.glyphText = count.formatted(.number.notation(.compactName))
        view.titleVisibility = .hidden
        view.subtitleVisibility = .hidden
        view.prepareForDisplay()
    }
}
#else
private struct NativeClusterMarker: NSViewRepresentable {
    let count: Int
    func makeNSView(context: Context) -> MKMarkerAnnotationView {
        MKMarkerAnnotationView(annotation: MKPointAnnotation(), reuseIdentifier: nil)
    }
    func updateNSView(_ view: MKMarkerAnnotationView, context: Context) {
        view.markerTintColor = .systemRed
        view.glyphText = count.formatted(.number.notation(.compactName))
        view.titleVisibility = .hidden
        view.subtitleVisibility = .hidden
        view.prepareForDisplay()
    }
}
#endif
