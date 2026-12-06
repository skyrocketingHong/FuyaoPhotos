import SwiftUI
import MapKit

struct ContentView: View {
    @Bindable var workspace: PhotoWorkspace
    @AppStorage(CardAppearance.storageKey) private var cardAppearance = CardAppearance.system.rawValue
    private var darkroomCards: Bool { cardAppearance == CardAppearance.darkroom.rawValue }
    var body: some View {
        Group {
#if os(macOS)
            DesktopWorkspaceView(workspace: workspace)
                .frame(minWidth: 760, minHeight: 560)
#else
            tabs
#endif
        }
        .environment(workspace)
        .preferredColorScheme(darkroomCards && PhotoWorkspace.Tab.photoTabs.contains(workspace.selectedTab) ? .dark : nil)
        .modifier(PackageImportPresentation(workspace: workspace))
    }

    private var tabs: some View {
        TabView(selection: $workspace.selectedTab) {
            Tab("tab.map", systemImage: "map", value: PhotoWorkspace.Tab.map) {
                PhotoMapScreen()
                    .tint(.accentColor)
#if !os(macOS)
                    .toolbarBackground(.hidden, for: .tabBar)
#endif
            }
            Tab("tab.cards", systemImage: "photo.badge.plus", value: PhotoWorkspace.Tab.cards) {
                PhotoCardScreen(session: workspace.cards)
                    .tint(.accentColor)
#if !os(macOS)
                    .toolbarBackground(.visible, for: .tabBar)
                    .toolbarColorScheme(darkroomCards ? .dark : nil, for: .tabBar)
#endif
            }
            Tab("tab.metadata", systemImage: "info.circle", value: PhotoWorkspace.Tab.metadata) {
                MetadataScreen(state: workspace.metadataEdits)
                    .tint(.accentColor)
#if !os(macOS)
                    .toolbarBackground(.visible, for: .tabBar)
#endif
            }
            Tab("tab.colors", systemImage: "eyedropper.halffull", value: PhotoWorkspace.Tab.colors) {
                ColorsScreen()
                    .tint(.accentColor)
            }
#if !os(macOS)
            if #available(iOS 27, *) {
                Tab("settings.title", systemImage: "gearshape", value: PhotoWorkspace.Tab.settings, role: .prominent) {
                    SettingsView()
                        .tint(.accentColor)
                }
            } else {
                Tab("settings.title", systemImage: "gearshape", value: PhotoWorkspace.Tab.settings) {
                    SettingsView()
                        .tint(.accentColor)
                }
            }
#endif
        }
#if os(iOS)
        .tabViewStyle(.sidebarAdaptable)
#endif
        .tint(.yellow)
#if os(iOS)
        .background {
            NativeTabSelectionStyle(color: .yellow, selection: workspace.selectedTab)
                .frame(width: 0, height: 0).accessibilityHidden(true)
        }
#endif
    }
}

struct PhotoMapScreen: View {
    @Namespace private var mapScope
    @Namespace private var markerTransition
    @State private var markerOrigin: MapMarkerOrigin?
    @State private var session = MapSession()
    @State private var showingOptions = false
    @State private var showingModes = false
    @State private var showingExport = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var editAfterDismiss: [String]?
    @State private var availableSize: CGSize = .zero
    @Environment(\.layoutDirection) private var layoutDirection
    @State private var clusterNavigationPath: [PhotoLocation] = []
    @Environment(PhotoWorkspace.self) private var workspace

    @MainActor init(session: MapSession? = nil) { _session = State(initialValue: session ?? MapSession()) }

    private var showsSelectionPane: Bool { availableSize.width >= 900 }
    private var selectionPaneWidth: CGFloat { min(420, max(320, availableSize.width * 0.34)) }

    var body: some View {
        @Bindable var session = session
        NavigationStack {
            HStack(spacing: 0) {
                MapContainerView(session: session, scope: mapScope, markerTransition: markerTransition,
                                 onMarkerSelected: recordMarkerSelection)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
#if !os(macOS)
                    .overlay(alignment: .bottomTrailing) {
                        VStack(spacing: 0) {
                            mapStyleMenu.frame(width: 44, height: 44)
                            mapOptionsButton.frame(width: 44, height: 44)
                            exportMapButton.frame(width: 44, height: 44)
                            fitPhotosButton.frame(width: 44, height: 44)
                            Divider().frame(width: 24)
                            locationButton.frame(width: 44, height: 44)
                        }
                        .frame(width: 44)
                        .glassEffect(.regular.interactive(), in: .capsule)
                        .fixedSize(horizontal: true, vertical: true)
                        .labelStyle(.iconOnly)
                        .buttonStyle(.plain)
                        .padding(20)
                    }
#endif
                if showsSelectionPane, let presentation = session.presentation {
                    Divider()
                    MapSelectionPane(presentation: presentation, session: session,
                                     navigationPath: $clusterNavigationPath,
                                     close: { session.presentation = nil }, addCard: addCard)
                        .id(presentation.id)
                        .frame(width: selectionPaneWidth)
                        .frame(maxHeight: .infinity)
                        .background(.regularMaterial)
                        .transition(selectionPaneTransition(for: presentation))
                }
            }
            .coordinateSpace(.named(markerTransition))
            .animation(reduceMotion ? .easeOut(duration: 0.15) : .easeInOut(duration: 0.2),
                       value: session.presentation?.id)
            .safeAreaInset(edge: .top, spacing: 0) {
                if session.phase == .loading {
                    PhotoPageIntro(title: "tab.map", description: "map.intro.description", symbol: "map")
                        .padding(20)
                        .background(.background, in: .rect(cornerRadius: 20))
                        .padding(.horizontal, 20)
                        .padding(.top, 8)
                }
            }
            .onGeometryChange(for: CGSize.self) { $0.size } action: { availableSize = $0 }
#if !os(macOS)
            .toolbarVisibility(.hidden, for: .navigationBar)
#else
            .toolbar {
                ToolbarItemGroup(placement: .primaryAction) {
                    mapStyleMenu
                        .labelStyle(.iconOnly)
                        .buttonBorderShape(.circle)
                        .help(Text("sidebar.map.style"))
                    YearFilterMenu(selectedYear: $session.selectedYear, availableYears: session.availableYears)
                        .accessibilityLabel(Text("year.filter.title"))
                        .buttonBorderShape(.circle)
                        .menuIndicator(.hidden)
                        .help(Text("year.filter.title"))
                }
                ToolbarItemGroup(placement: .primaryAction) {
                    mapOptionsButton
                        .labelStyle(.iconOnly)
                        .buttonBorderShape(.circle)
                        .help(Text("map.options"))
                    exportMapButton
                        .labelStyle(.iconOnly)
                        .buttonBorderShape(.circle)
                        .help(Text("map.export.title"))
                    fitPhotosButton
                        .labelStyle(.iconOnly)
                        .buttonBorderShape(.circle)
                        .help(Text("map.fit.photos"))
                    locationButton.labelStyle(.iconOnly).help(Text("map.location"))
                }
            }
#endif
        }
        .mapScope(mapScope)
        .modifier(MapLifecycleModifier(session: session))
        .sheet(isPresented: $showingExport) { MapExportSheet(session: session) }
        .onChange(of: session.presentation?.id) { _, _ in clusterNavigationPath = [] }
        .sheet(item: Binding(
            get: { showsSelectionPane ? nil : session.presentation },
            set: { if !showsSelectionPane { session.presentation = $0 } }
        ), onDismiss: {
            if let ids = editAfterDismiss { editAfterDismiss = nil; workspace.editPhotos(ids) }
        }) { presentation in
            selectionSheet(for: presentation)
        }
    }

    private func recordMarkerSelection(_ presentation: MapPresentation,
                                       _ marker: PresentedMapCluster.ID, _ frame: CGRect?) {
        markerOrigin = MapMarkerOrigin(presentationID: presentation.id, markerID: marker,
                                       frame: frame, shellSize: availableSize)
    }

    @ViewBuilder private func selectionSheet(for presentation: MapPresentation) -> some View {
        let sheet = Group {
            switch presentation {
            case .photo(let location):
                PhotoDetailSheet(location: location, thumbnails: session.library.thumbnails,
                                 indexVersion: session.library.indexVersion, addCard: addCard)
            case .cluster(let selection):
                ClusterPhotosView(selection: selection, library: session.library, addCard: addCard,
                                  navigationPath: $clusterNavigationPath)
            }
        }
#if os(iOS)
        if #available(iOS 27, *), reduceMotion {
            sheet.navigationTransition(.crossFade)
        } else if !reduceMotion, let origin = markerOrigin, origin.presentationID == presentation.id,
                  origin.isVisible(in: availableSize) {
            sheet.navigationTransition(.zoom(sourceID: origin.markerID, in: markerTransition))
        } else { sheet }
#else
        sheet
#endif
    }

    private func selectionPaneTransition(for presentation: MapPresentation) -> AnyTransition {
        if reduceMotion { return .opacity }
        guard let origin = markerOrigin, origin.presentationID == presentation.id,
              origin.isVisible(in: availableSize), let frame = origin.frame else {
            return .move(edge: .trailing).combined(with: .opacity)
        }
        let paneCenterX = layoutDirection == .leftToRight
            ? availableSize.width - selectionPaneWidth / 2 : selectionPaneWidth / 2
        let transform = MapPaneScale(x: frame.width / selectionPaneWidth, y: frame.height / availableSize.height)
#if os(macOS)
        let duration = 0.36
#else
        let duration = 0.54
#endif
        return .modifier(active: transform, identity: MapPaneScale(x: 1, y: 1))
            .combined(with: .offset(x: frame.midX - paneCenterX, y: frame.midY - availableSize.height / 2))
            .animation(.timingCurve(0.32, 0.72, 0, 1, duration: duration))
    }

    private func addCard(_ id: String) {
        if showsSelectionPane {
            session.presentation = nil
            workspace.editPhotos([id])
        } else {
            editAfterDismiss = [id]
            session.presentation = nil
        }
    }

    private var mapStyleMenu: some View {
        Button { showingModes = true } label: {
            MapActionLabel(title: "map.modes", symbol: session.options.style.icon)
        }
            .popover(isPresented: $showingModes) {
                MapModesView(session: session)
                    .modifier(NativePresentationDefaults())
#if os(iOS)
                    .presentationCompactAdaptation(.sheet)
                    .presentationDetents([.medium, .large])
#endif
            }
    }

    private var exportMapButton: some View {
        Button { showingExport = true } label: {
            MapActionLabel(title: "map.export.title", symbol: "square.and.arrow.up")
        }
        .disabled(session.phase != .ready || session.library.isLoading || session.library.photoCount == 0)
    }

    private var locationButton: some View {
        Button {
            session.locateUser(animated: !reduceMotion)
        } label: {
            if session.location.locating { ProgressView().controlSize(.small) }
            else { MapActionLabel(title: "map.location", symbol: "location.fill") }
        }
        .disabled(session.location.locating)
        .accessibilityLabel(Text("map.location"))
        .alert("map.location", isPresented: Binding(get: { session.location.errorMessage != nil },
            set: { if !$0 { session.location.errorMessage = nil } })) {
                Button("done", role: .cancel) { }
            } message: { Text(session.location.errorMessage ?? "") }
    }

    private var mapOptionsButton: some View {
        Button { showingOptions = true } label: {
            MapActionLabel(title: "map.options", symbol: "slider.horizontal.3")
        }
            .popover(isPresented: $showingOptions) {
                MapOptionsView(session: session)
                    .modifier(NativePresentationDefaults())
#if !os(macOS)
                    .presentationCompactAdaptation(.sheet)
                    .presentationDetents([.medium, .large])
#endif
            }
    }

    private var fitPhotosButton: some View {
        Button {
            Task { await session.fitPhotos(animated: !reduceMotion) }
        } label: {
            MapActionLabel(title: "map.fit.photos", symbol: "arrow.up.left.and.arrow.down.right")
        }
        .disabled(!session.hasQueryResult)
    }
}

private struct MapMarkerOrigin {
    let presentationID: String
    let markerID: PresentedMapCluster.ID
    let frame: CGRect?
    let shellSize: CGSize

    func isVisible(in size: CGSize) -> Bool {
        guard size == shellSize, let frame, !frame.isEmpty else { return false }
        return CGRect(origin: .zero, size: size).contains(frame)
    }
}

private struct MapPaneScale: ViewModifier {
    let x: CGFloat
    let y: CGFloat

    func body(content: Content) -> some View {
        content.scaleEffect(x: x, y: y)
    }
}

private struct MapActionLabel: View {
    let title: LocalizedStringKey
    let symbol: String
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    var body: some View {
        Label {
            Text(title)
        } icon: {
            Image(systemName: symbol)
#if os(iOS)
                .resizable().scaledToFit().frame(width: 20, height: 20)
#endif
                .contentTransition(reduceMotion ? .identity : .symbolEffect(.replace))
                .animation(reduceMotion ? nil : .easeOut(duration: 0.2), value: symbol)
        }
#if os(iOS)
            .frame(width: 44, height: 44)
            .contentShape(Rectangle())
            .modifier(PhotoActionForeground())
#endif
    }
}

private struct MapSelectionPane: View {
    let presentation: MapPresentation
    let session: MapSession
    @Binding var navigationPath: [PhotoLocation]
    let close: () -> Void
    let addCard: (String) -> Void

    var body: some View {
        switch presentation {
        case .photo(let location):
            PhotoDetailSheet(location: location, thumbnails: session.library.thumbnails,
                             indexVersion: session.library.indexVersion, addCard: addCard,
                             embedded: true, onClose: close)
        case .cluster(let selection):
            ClusterPhotosView(selection: selection, library: session.library, addCard: addCard,
                              navigationPath: $navigationPath, embedded: true, onClose: close)
        }
    }
}

private struct MapLifecycleModifier: ViewModifier {
    let session: MapSession
    @Environment(\.scenePhase) private var scenePhase

    func body(content: Content) -> some View {
        content
            .task { await session.activate() }
            .onChange(of: scenePhase) { _, phase in
                if phase == .active { Task { await session.activate() } }
                else { session.pause() }
            }
            .onDisappear { session.pause() }
            .onChange(of: session.library.indexVersion) { _, _ in session.indexDidChange() }
            .onChange(of: session.library.authorizationStatus) { _, _ in session.authorizationDidChange() }
            .onChange(of: AppSettings.shared.customStartYear) { _, _ in session.applySettings() }
            .onChange(of: AppSettings.shared.mapCoordinateSystem) { previous, _ in
                session.coordinateSystemDidChange(from: previous)
            }
    }
}
