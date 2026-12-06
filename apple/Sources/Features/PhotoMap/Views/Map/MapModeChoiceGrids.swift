import SwiftUI
import MapKit
#if os(macOS)
import AppKit
#endif

struct MapStyleChoiceGrid: View {
    @Binding var selection: MapStyleMode
    let appearance: MapAppearance
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        MapModeChoiceGrid(choices: MapStyleMode.allCases, selection: $selection,
                          minimumWidth: 76, title: \.localizedName) { style in
            MapStylePreview(style: style)
                .environment(\.colorScheme, appearance.colorScheme ?? colorScheme)
        }
    }
}

struct MapDisplayModeChoiceGrid: View {
    @Binding var selection: MapDisplayMode

    var body: some View {
        MapModeChoiceGrid(choices: MapDisplayMode.allCases, selection: $selection,
                          minimumWidth: 90, title: \.localizedName) { mode in
            Image("MapPreview-" + mode.id).resizable().scaledToFit()
        }
    }
}

private struct MapModeChoiceGrid<Choice: Identifiable, Preview: View>: View where Choice.ID == String {
    let choices: [Choice]
    @Binding var selection: Choice
    let minimumWidth: CGFloat
    let title: (Choice) -> LocalizedStringKey
    @ViewBuilder let preview: (Choice) -> Preview
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.layoutDirection) private var layoutDirection
#if os(macOS)
    @State private var selectionDuration = 0.28
#else
    private let selectionDuration = 0.42
#endif

    var body: some View {
        let column = GridItem(.adaptive(minimum: dynamicTypeSize.isAccessibilitySize ? 130 : minimumWidth),
                              alignment: .top)
        LazyVGrid(columns: [column], spacing: 12) {
            ForEach(choices) { choice in
                Button { select(choice) } label: {
                    let title = title(choice)
                    VStack(spacing: 8) {
                        preview(choice)
                            .aspectRatio(1, contentMode: .fit)
                            .clipShape(.rect(cornerRadius: 14))
                            .anchorPreference(key: MapModePreviewBounds.self, value: .bounds) { [choice.id: $0] }
                            .accessibilityHidden(true)
                        Text(title).font(.subheadline.weight(.medium)).foregroundStyle(.primary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .frame(maxWidth: .infinity, alignment: .top)
                    .contentShape(Rectangle())
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(Text(title))
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(selection.id == choice.id ? .isSelected : [])
            }
        }
        .overlayPreferenceValue(MapModePreviewBounds.self) { bounds in
            GeometryReader { geometry in
                Group {
                    if let anchor = bounds[selection.id] {
                        let rect = geometry[anchor]
                        if reduceMotion {
                            WrappedMapModeOutline.stroke(size: rect.size)
                                .offset(x: rect.minX, y: rect.minY)
                                .id(selection.id).transition(.opacity)
                        } else {
                            let rows = Set(bounds.values.map { geometry[$0].minY }).sorted()
                            WrappedMapModeOutline(rect: rect, rows: rows, width: geometry.size.width,
                                                  layoutDirection: layoutDirection)
                        }
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                .clipped()
                .environment(\.layoutDirection, .leftToRight)
                .animation(.easeInOut(duration: reduceMotion ? 0.15 : selectionDuration), value: selection.id)
                .id(geometry.size.width)
                .id(dynamicTypeSize)
            }
            .allowsHitTesting(false)
            .accessibilityHidden(true)
        }
    }

    private func select(_ choice: Choice) {
        guard choice.id != selection.id else { return }
#if os(macOS)
        selectionDuration = NSApp.currentEvent?.type == .keyDown ? 0.20 : 0.28
#endif
        selection = choice
    }
}

private struct WrappedMapModeOutline: View, Animatable {
    var position: CGFloat
    let rows: [CGFloat]
    let width: CGFloat
    let size: CGSize
    let layoutDirection: LayoutDirection

    private var margin: CGFloat { size.width / 2 + 4 }
    private var stride: CGFloat { max(1, width + 2 * margin) }

    init(rect: CGRect, rows: [CGFloat], width: CGFloat, layoutDirection: LayoutDirection) {
        self.rows = rows
        self.width = width
        self.size = rect.size
        self.layoutDirection = layoutDirection
        position = 0
        let row = rows.firstIndex(of: rect.minY) ?? 0
        let logicalCenter = layoutDirection == .leftToRight ? rect.midX : width - rect.midX
        position = CGFloat(row) * stride + margin + logicalCenter
    }

    var animatableData: CGFloat {
        get { position }
        set { position = newValue }
    }

    var body: some View {
        let index = max(0, min(rows.count - 1, Int(position / stride)))
        let localCenter = position - CGFloat(index) * stride - margin
        let center = layoutDirection == .leftToRight ? localCenter : width - localCenter
        Self.stroke(size: size)
            .offset(x: center - size.width / 2, y: rows[index])
    }

    static func stroke(size: CGSize) -> some View {
        RoundedRectangle(cornerRadius: 14)
            .strokeBorder(Color.accentColor, lineWidth: 3)
            .frame(width: size.width, height: size.height)
    }
}

private struct MapModePreviewBounds: PreferenceKey {
    static var defaultValue: [String: Anchor<CGRect>] { [:] }

    static func reduce(value: inout [String: Anchor<CGRect>], nextValue: () -> [String: Anchor<CGRect>]) {
        value.merge(nextValue(), uniquingKeysWith: { _, newest in newest })
    }
}

private struct MapStylePreview: View {
    let style: MapStyleMode
    @Environment(\.colorScheme) private var colorScheme
    @State private var image: Image?
    @State private var request: MKMapSnapshotter?
    @State private var failed = false

    var body: some View {
        ZStack {
            Rectangle().fill(.fill.quaternary)
            if let image { image.resizable().scaledToFit() }
            else if failed {
                VStack(spacing: 6) {
                    Image(systemName: style.icon).font(.title2)
                    Text("map.preview.unavailable").font(.caption2).multilineTextAlignment(.center)
                }.foregroundStyle(.secondary).padding(6)
            }
            else { ProgressView().controlSize(.small) }
        }
        .task(id: colorScheme) {
            request?.cancel()
            image = nil; failed = false
            let options = MKMapSnapshotter.Options()
            options.region = Self.appleParkRegion
            options.size = CGSize(width: 180, height: 180)
            switch style {
            case .explore: options.preferredConfiguration = MKStandardMapConfiguration()
            case .muted: options.preferredConfiguration = MKStandardMapConfiguration(emphasisStyle: .muted)
            case .satellite: options.preferredConfiguration = MKImageryMapConfiguration()
            case .hybrid: options.preferredConfiguration = MKHybridMapConfiguration()
            }
#if os(macOS)
            options.appearance = NSAppearance(named: colorScheme == .dark ? .darkAqua : .aqua)
#else
            options.traitCollection = UITraitCollection(userInterfaceStyle: colorScheme == .dark ? .dark : .light)
#endif
            let snapshotter = MKMapSnapshotter(options: options)
            request = snapshotter
            do {
                let snapshot = try await snapshotter.start()
                try Task.checkCancellation()
#if os(macOS)
                image = Image(nsImage: snapshot.image)
#else
                image = Image(uiImage: snapshot.image)
#endif
            } catch { if !Task.isCancelled { failed = true } }
        }
        .onDisappear { request?.cancel() }
    }

    private static var appleParkRegion: MKCoordinateRegion {
        // Apple Maps place 559098170073364042: 37.334859, -122.0090403.
        // A southwest offset places the ring toward the upper right, like the Maps icon.
        MKCoordinateRegion(
            center: CLLocationCoordinate2D(latitude: 37.3336, longitude: -122.0117),
            latitudinalMeters: 1_000,
            longitudinalMeters: 1_000
        )
    }
}
