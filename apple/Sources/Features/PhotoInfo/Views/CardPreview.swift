import SwiftUI
#if !os(macOS)
import UIKit
#endif

@MainActor @Observable final class CardPreviewState {
    var hdr = true
    var original = false
    var playing = false
    var fullScreen = false
    var isRendering = false
    @ObservationIgnored var departureFrame: PhotoPreviewSnapshot?
    @ObservationIgnored var currentRendition: CardPreviewRendition?
    @ObservationIgnored private(set) var fullScreenSeed: CardPreviewRendition?

    func finishLivePlayback() {
        playing = false
    }

    func openFullScreen(for document: CardDocument) {
        finishLivePlayback()
        fullScreenSeed = matchingRendition(currentRendition, for: document)
        fullScreen = true
    }

    func returnSeed(for document: CardDocument) -> CardPreviewRendition? {
        matchingRendition(fullScreenSeed, for: document)
    }

    func releaseFullScreenSeed() {
        fullScreenSeed = nil
    }

    private func matchingRendition(_ rendition: CardPreviewRendition?, for document: CardDocument) -> CardPreviewRendition? {
        guard let rendition, rendition.matches(document, hdr: hdr, original: original) else { return nil }
        return rendition
    }
}

struct CardPreviewSurface: View {
    let document: CardDocument
    @Bindable var controls: CardPreviewState
    var zoom: Namespace.ID
    var session: CardSession? = nil
    var onFrame: (() -> Void)? = nil

    private var isCurrent: Bool { session.map { $0.selectedID == document.id } ?? true }

    var body: some View {
        ZStack {
            CardPreviewImage(document: document, hdr: controls.hdr, fullResolution: false,
                             original: isCurrent && controls.original, isCurrent: isCurrent,
                             geometryLink: session != nil ? zoom : nil,
                             seed: isCurrent ? controls.returnSeed(for: document) : nil,
                             onRenderingChanged: { if isCurrent { controls.isRendering = $0 } },
                             onFrame: { rendition in
                                 guard isCurrent else { return }
                                 controls.currentRendition = rendition
                                 controls.departureFrame = rendition.frame
                                 if !controls.fullScreen { controls.releaseFullScreenSeed() }
                                 onFrame?()
                             })
            if isCurrent, controls.playing, let movie = document.sourceMovieURL {
                CardLivePhotoPreview(resources: [document.sourceURL, movie], movieURL: movie) {
                    if isCurrent { controls.finishLivePlayback() }
                }
            }
        }
#if os(iOS)
            // Zoom-transition source identity; the push itself is owned by the canvas,
            // outside the filmstrip's lazy pager.
            .matchedTransitionSource(id: document.id, in: zoom)
#endif
            .onDisappear {
                guard isCurrent else { return }
                controls.finishLivePlayback()
                controls.isRendering = false
                if controls.departureFrame?.documentID == document.id { controls.departureFrame = nil }
                if controls.currentRendition?.frame.documentID == document.id { controls.currentRendition = nil }
            }
    }
}

fileprivate struct PreviewKey: Equatable {
    let id: UUID
    let sourceURL: URL
    let card: PhotoCard
    let hdr: Bool
    let full: Bool
    let original: Bool
}

struct CardPreviewRendition {
    fileprivate let key: PreviewKey
    let frame: PhotoPreviewSnapshot
    let effectiveHDR: Bool

    func matches(_ document: CardDocument, hdr: Bool, original: Bool) -> Bool {
        key.id == document.id && key.sourceURL == document.sourceURL && key.card == document.card
            && key.hdr == hdr && key.original == original
    }
}

private struct CardPreviewImage: View {
    let document: CardDocument
    let hdr: Bool
    let fullResolution: Bool
    var original = false
    var isCurrent = true
    var geometryLink: Namespace.ID? = nil
    var seed: CardPreviewRendition? = nil
    var onRenderingChanged: ((Bool) -> Void)?
    var onFrame: ((CardPreviewRendition) -> Void)?
    @State private var rendition: CardPreviewRendition?
    @State private var loading = false
    @State private var error: String?
    @State private var renderingID: UUID?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var key: PreviewKey {
        PreviewKey(id: document.id, sourceURL: document.sourceURL, card: document.card,
                   hdr: hdr, full: fullResolution, original: original)
    }

    var body: some View {
        ZStack {
            Color.clear
            if let display = rendition ?? seed {
                GeometryReader { geometry in
                    let image = display.frame.image
                    let scale = min(geometry.size.width / CGFloat(image.width), geometry.size.height / CGFloat(image.height))
                    let size = CGSize(width: CGFloat(image.width) * scale, height: CGFloat(image.height) * scale)
                    photo(display, size: size)
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                }
            }
            if loading {
                VStack(spacing: 8) {
                    Image(systemName: "photo.on.rectangle.angled")
                        .font(.title2)
                        .symbolEffect(.pulse, isActive: !reduceMotion)
                    Text("card.preview.loading").font(.footnote)
                }
                .foregroundStyle(.primary)
                .padding(12)
                .background(.regularMaterial, in: .rect(cornerRadius: 12))
            }
            if let error {
                Text(error).padding().foregroundStyle(.primary)
                    .background(.regularMaterial, in: .rect(cornerRadius: 12))
            }
        }
        .accessibilityLabel(Text("card.preview"))
        .onChange(of: isCurrent) { _, isCurrent in
            guard isCurrent else { return }
            onRenderingChanged?(loading)
            if let rendition, rendition.key == key { onFrame?(rendition) }
        }
        .task(id: key) { [key] in
            let taskID = UUID()
            renderingID = taskID
            onRenderingChanged?(true)
            defer {
                if renderingID == taskID { onRenderingChanged?(false) }
            }
            loading = true; error = nil
            let requestedHDR = key.hdr && document.metadata.hdr
            do {
                let dimension = fullResolution ? CGFloat(max(document.metadata.width, document.metadata.height)) : 1800
                let rendered: CGImage
                if !requestedHDR, !fullResolution, let initial = document.initialSDRPreview {
                    rendered = initial
                } else {
                    rendered = try await CardImageProcessor.shared.preview(key.sourceURL, card: PhotoCard(),
                        hdr: requestedHDR, maxDimension: dimension)
                }
                let overlay = key.original ? nil : try await CardImageProcessor.shared.previewOverlay(key.sourceURL,
                    card: key.card, maxDimension: dimension)
                try Task.checkCancellation()
                guard renderingID == taskID else { return }
                let frame = PhotoPreviewSnapshot(documentID: key.id, sourceURL: key.sourceURL,
                                                 image: rendered, overlay: overlay)
                let rendition = CardPreviewRendition(key: key, frame: frame, effectiveHDR: requestedHDR)
                self.rendition = rendition
                onFrame?(rendition)
                loading = false
            } catch is CancellationError { }
            catch {
                guard !Task.isCancelled, renderingID == taskID else { return }
                self.error = (error as? CardError)?.localizedDescription ?? CardError.invalidImage.localizedDescription
                loading = false
            }
        }
    }

    @ViewBuilder private func photo(_ rendition: CardPreviewRendition, size: CGSize) -> some View {
        let artwork = HDRImageView(image: rendition.frame.image, enabled: rendition.effectiveHDR)
            .overlay {
                if !original, let overlay = rendition.frame.overlay {
                    let rect = overlay.normalizedRect
                    Image(decorative: overlay.image, scale: 1)
                        .resizable()
                        .frame(width: rect.width * size.width, height: rect.height * size.height)
                        .clipShape(.rect(cornerRadius: overlay.normalizedRadius * size.width))
                        .position(x: rect.midX * size.width, y: rect.midY * size.height)
                        .allowsHitTesting(false)
                }
            }
            .frame(width: size.width, height: size.height)
#if os(macOS)
        if let geometryLink, !reduceMotion {
            artwork.matchedGeometryEffect(id: document.id, in: geometryLink)
                .transition(.identity)
        } else { artwork }
#else
        artwork
#endif
    }
}

struct CardFullPreview: View {
    let document: CardDocument
    let hdr: Bool
    let original: Bool
    var seed: CardPreviewRendition? = nil
    var geometryLink: Namespace.ID? = nil
    var close: (() -> Void)? = nil
    @State private var zoom = 1.0
    @State private var committedZoom = 1.0
    @State private var resetVersion = 0
    @State private var isWide = false
    @Environment(\.dismiss) private var dismiss
#if os(macOS)
    @AccessibilityFocusState private var closeFocused: Bool
#endif

    var body: some View {
        GeometryReader { geometry in
            if geometry.size.width >= 800 {
                HStack(spacing: 0) {
                    previewContent
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                    Divider()
                    previewInspector
                        .frame(width: 220)
                }
            } else {
                previewContent
            }
        }
        .background(PhotoPreviewTheme.surface)
        .onGeometryChange(for: Bool.self) { $0.size.width >= 800 } action: { isWide = $0 }
        .navigationTitle("card.preview")
#if os(iOS)
        .toolbarVisibility(.visible, for: .navigationBar)
#endif
        .toolbar {
#if os(macOS)
            ToolbarItem(placement: .cancellationAction) {
                Button("close", systemImage: "xmark") { if let close { close() } else { dismiss() } }
                    .labelStyle(.iconOnly)
                    .accessibilityFocused($closeFocused)
            }
#endif
            ToolbarItem(placement: .automatic) {
                if !isWide {
                    Button("card.preview.reset", systemImage: "1.magnifyingglass", action: resetPreview)
                        .buttonBorderShape(.circle)
                }
            }
        }
#if os(macOS)
        .task { closeFocused = true }
#endif
    }

    private var previewInspector: some View {
        Form {
            Section("card.preview.status") {
                LabeledContent("card.preview.source") {
                    Text(original ? "card.preview.original" : "card.preview.edited")
                }
                LabeledContent("photo.dimensions") {
                    Text("\(document.metadata.width) × \(document.metadata.height)")
                        .monospacedDigit()
                }
                if document.metadata.hdr {
                    LabeledContent("HDR") {
                        Text(hdr ? "photo.info.yes" : "photo.info.no")
                    }
                }
#if os(macOS)
                LabeledContent("card.preview.zoom") {
                    Text(zoom, format: .percent.precision(.fractionLength(0)))
                        .monospacedDigit()
                }
#endif
            }
            Section {
                Button("card.preview.reset", systemImage: "1.magnifyingglass", action: resetPreview)
            }
        }
        .photoPageForm()
    }

    private func resetPreview() {
#if os(macOS)
        zoom = 1; committedZoom = 1
#else
        resetVersion += 1
#endif
    }

    private var previewContent: some View {
        zoomableContent
            .background { PhotoImageShadow(aspectRatio: CGFloat(document.metadata.width) / CGFloat(max(1, document.metadata.height))) }
            .background { PhotoWorkspaceBackdrop(sourceURL: document.sourceURL) }
    }

    @ViewBuilder private var zoomableContent: some View {
#if os(macOS)
        GeometryReader { geometry in
            ScrollView([.horizontal, .vertical]) {
                CardPreviewImage(document: document, hdr: hdr, fullResolution: true, original: original,
                                 geometryLink: geometryLink, seed: seed)
                    .frame(width: geometry.size.width * zoom, height: geometry.size.height * zoom)
            }
            .gesture(MagnifyGesture().onChanged { value in
                zoom = min(8, max(1, committedZoom * value.magnification))
            }.onEnded { _ in committedZoom = zoom })
        }
#else
        NativeZoomablePreview(resetVersion: resetVersion) {
            CardPreviewImage(document: document, hdr: hdr, fullResolution: true, original: original, seed: seed)
        }
#endif
    }
}
