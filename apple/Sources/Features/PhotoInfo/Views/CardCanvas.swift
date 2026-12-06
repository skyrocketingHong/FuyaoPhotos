import SwiftUI
#if os(macOS)
import AppKit
#endif

struct CardCanvas: View {
    @Bindable var session: CardSession
    var zoom: Namespace.ID
    @Binding var replaceConfirmation: Bool
    @Binding var closeConfirmation: Bool
    let open: () -> Void
    let save: () -> Void
    let close: () -> Void
    let confirmReplace: () -> Void
    let confirmClose: () -> Void
    @Bindable var preview: CardPreviewState
    @State private var textEditingActive = false
    @FocusState private var focusedField: CardField?
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @AccessibilityFocusState private var fullPreviewButtonFocused: Bool
#if os(macOS)
    @State private var returningFromFullScreen: UUID?
#endif
    let inspectorSelection: CardInspectorSelection

    var body: some View {
        GeometryReader { geometry in
            if let document = session.current {
#if os(macOS)
                if preview.fullScreen {
                    CardFullPreview(document: document, hdr: preview.hdr, original: preview.original,
                                    seed: preview.fullScreenSeed, geometryLink: zoom,
                                    close: closeFullPreview)
                        .transition(.identity)
                } else {
                    workspace(document, size: geometry.size)
                        .transition(.identity)
                }
#else
                workspace(document, size: geometry.size)
#endif
            }
        }
        .onChange(of: focusedField) { _, field in
            if let field { inspectorSelection.field = field }
            else { textEditingActive = false }
        }
        .onChange(of: session.selectedID) { _, _ in
            finishEditing()
            preview.playing = false
            preview.original = false
            preview.releaseFullScreenSeed()
        }
        .onChange(of: preview.fullScreen) { _, fullScreen in
            if fullScreen { finishEditing() }
        }
        .onDisappear { finishEditing() }
    }

    private func workspace(_ document: CardDocument, size: CGSize) -> some View {
        let metrics = PhotoPreviewMetrics(available: size)
        return PhotoPreviewPage(sourceURL: document.sourceURL, metrics: metrics,
            imageAspectRatio: CGFloat(document.metadata.width) / CGFloat(max(1, document.metadata.height)),
            allowsMediaOverflow: allowsPreviewOverflow) {
            CardFilmstrip(session: session, preview: preview, zoom: zoom,
                          processing: textEditingActive || preview.isRendering, allowsPreviewOverflow: allowsPreviewOverflow)
                .photoDevelopEffect(whenInserted: !allowsPreviewOverflow)
        } accessories: {
            CardActionStrip(document: document, preview: preview, photoCount: session.documents.count,
                            replaceConfirmation: $replaceConfirmation, closeConfirmation: $closeConfirmation,
                            open: open, save: save, close: close, showFullPreview: { openFullPreview(document) },
                            confirmReplace: confirmReplace, confirmClose: confirmClose,
                            saving: session.saving, completed: session.progress, total: session.total,
                            saved: session.savedCount != nil && session.errorMessage == nil,
                            fullPreviewButtonFocus: $fullPreviewButtonFocused)
        } content: {
            CardAdjustmentPanel(document: document, selection: inspectorSelection, textEditingActive: $textEditingActive,
                                expanded: metrics.isWide, focusedField: $focusedField)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
#if os(iOS)
        .navigationDestination(isPresented: $preview.fullScreen) {
            // Photos-style zoom push from the canvas photo; registered here, outside
            // the filmstrip's lazy pager.
            let destination = CardFullPreview(document: document, hdr: preview.hdr, original: preview.original,
                                              seed: preview.fullScreenSeed)
                .toolbarVisibility(.hidden, for: .tabBar)
            if #available(iOS 27, *) {
                destination.navigationTransition(reduceMotion ? AnyNavigationTransition(.crossFade)
                    : AnyNavigationTransition(.zoom(sourceID: document.id, in: zoom)))
            } else if reduceMotion { destination }
            else { destination.navigationTransition(.zoom(sourceID: document.id, in: zoom)) }
        }
#endif
    }

    private func finishEditing() {
        focusedField = nil
        textEditingActive = false
    }

    private func openFullPreview(_ document: CardDocument) {
#if os(macOS)
        returningFromFullScreen = nil
        withAnimation(fullScreenAnimation) { preview.openFullScreen(for: document) }
#else
        preview.openFullScreen(for: document)
#endif
    }

    private var allowsPreviewOverflow: Bool {
#if os(macOS)
        returningFromFullScreen != nil
#else
        false
#endif
    }

#if os(macOS)
    private func closeFullPreview() {
        let request = UUID()
        let animation = fullScreenAnimation
        if animation != nil { returningFromFullScreen = request }
        withAnimation(animation, completionCriteria: .removed) {
            preview.fullScreen = false
        } completion: {
            if returningFromFullScreen == request { returningFromFullScreen = nil }
            if !preview.fullScreen { fullPreviewButtonFocused = true }
        }
    }

    private var fullScreenAnimation: Animation? {
        guard !reduceMotion else { return nil }
        let duration = NSApp.currentEvent?.type == .keyDown ? 0.28 : Double(PhotoMotionTokens.themeMillis) / 1000
        return .timingCurve(0.32, 0.72, 0, 1, duration: duration)
    }
#endif
}

private struct CardActionStrip: View {
    let document: CardDocument
    @Bindable var preview: CardPreviewState
    let photoCount: Int
    @Binding var replaceConfirmation: Bool
    @Binding var closeConfirmation: Bool
    let open: () -> Void
    let save: () -> Void
    let close: () -> Void
    let showFullPreview: () -> Void
    let confirmReplace: () -> Void
    let confirmClose: () -> Void
    let saving: Bool
    let completed: Int
    let total: Int
    let saved: Bool
    let fullPreviewButtonFocus: AccessibilityFocusState<Bool>.Binding
    var body: some View {
        GeometryReader { geometry in
            let visible = visibleTools(for: geometry.size.width)
            PhotoPreviewActionRow(fillsWidth: geometry.size.width <= 520) {
                ForEach(visible, id: \.self) { tool in
                    control(for: tool, width: geometry.size.width)
                }
            }
            .frame(maxWidth: .infinity)
            .frame(maxHeight: .infinity, alignment: .center)
        }
        .frame(height: PhotoPreviewMetrics.toolHeight)
    }

    private enum Tool: Hashable {
        case live, hdr, compare, full, open, save, close, more
    }

    private var optionalTools: [Tool] {
#if os(macOS)
        var tools: [Tool] = []
#else
        var tools: [Tool] = [.open]
#endif
        if document.isLive { tools.append(.live) }
        if document.metadata.hdr { tools.append(.hdr) }
        tools.append(contentsOf: [.compare, .full])
        return tools
    }

    private var replacePrompt: LocalizedStringKey {
        photoCount == 1 ? "card.replace.confirm.one" : "card.replace.confirm.many"
    }

    private var closePrompt: LocalizedStringKey {
        photoCount == 1 ? "card.close.confirm.one" : "card.close.confirm.many"
    }

    private var closeLabel: LocalizedStringKey {
        photoCount == 1 ? "card.close.one" : "card.close.many"
    }

    private func visibleTools(for width: CGFloat) -> [Tool] {
#if os(macOS)
        return optionalTools
#else
        let persistentTools: [Tool] = [.save, .close, .more]
        let slots = max(persistentTools.count, Int(max(0, width) / PhotoPreviewMetrics.inlineToolWidth))
        return Array(optionalTools.prefix(slots - persistentTools.count)) + persistentTools
#endif
    }

    private func overflowTools(for width: CGFloat) -> [Tool] {
        let visible = Set(visibleTools(for: width))
        return optionalTools.filter { !visible.contains($0) }
    }

    @ViewBuilder private func control(for tool: Tool, width: CGFloat) -> some View {
        switch tool {
        case .live:
            CircularIconToggle("card.live.preview", systemImage: preview.playing ? "stop.circle" : "livephoto",
                               isOn: $preview.playing)
        case .hdr:
            CircularIconToggle("HDR", imageAsset: "HDR", isOn: $preview.hdr)
        case .compare:
            CircularIconToggle("card.compare", systemImage: "square.on.square", isOn: $preview.original)
        case .full:
            CircularIconButton("card.preview.full", systemImage: "arrow.up.left.and.arrow.down.right", action: showFullPreview)
                .accessibilityFocused(fullPreviewButtonFocus)
        case .open:
            CircularIconButton("card.open", systemImage: "photo.badge.plus", action: open)
                .confirmationDialog(replacePrompt, isPresented: $replaceConfirmation, titleVisibility: .visible) {
                    Button("card.replace", role: .destructive, action: confirmReplace)
                    Button("card.cancel", role: .cancel) { }
                }
        case .save:
            Button(action: save) {
                SaveProgressLabel(title: photoCount == 1 ? "card.save.action.one" : "card.save.action.many",
                    active: saving, completed: completed, total: total, compact: true, saved: saved)
            }
            .photoIconControlStyle(.primary)
        case .close:
            CircularIconButton(closeLabel, systemImage: "xmark", action: close)
                .confirmationDialog(closePrompt, isPresented: $closeConfirmation, titleVisibility: .visible) {
                    Button(closeLabel, role: .destructive, action: confirmClose)
                    Button("card.cancel", role: .cancel) {}
                }
        case .more:
            if overflowTools(for: width).contains(.open) {
                moreMenu(for: width)
                    .confirmationDialog(replacePrompt, isPresented: $replaceConfirmation, titleVisibility: .visible) {
                        Button("card.replace", role: .destructive, action: confirmReplace)
                        Button("card.cancel", role: .cancel) { }
                    }
            } else {
                moreMenu(for: width)
            }
        }
    }

    private func moreMenu(for width: CGFloat) -> some View {
        let overflow = overflowTools(for: width)
        let previewTools = overflow.filter { $0 != .open }
        return PhotoPreviewMenu(title: "card.more") {
            Section {
                if overflow.contains(.open) { menuAction(for: .open) }
                PackageImportButton()
            }
            if !previewTools.isEmpty {
                Section {
                    ForEach(previewTools, id: \.self) { menuAction(for: $0) }
                }
            }
            if let url = document.exportURL, !document.isLive || document.exportIsMotionPhoto {
                Section {
                    ShareLink(item: url) { Label("card.share", systemImage: "square.and.arrow.up") }
                }
            }
            Section {
                Button("card.style.reset", systemImage: "arrow.counterclockwise") {
                    document.card.style = PhotoCardStyle()
                }
            }
        }
    }

    @ViewBuilder private func menuAction(for tool: Tool) -> some View {
        switch tool {
        case .live:
            Toggle("card.live.preview", systemImage: preview.playing ? "stop.circle" : "livephoto", isOn: $preview.playing)
        case .hdr:
            Toggle(isOn: $preview.hdr) { Label { Text("HDR") } icon: { Image("HDR") } }
        case .compare:
            Toggle("card.compare", systemImage: "square.on.square", isOn: $preview.original)
        case .full:
            Button("card.preview.full", systemImage: "arrow.up.left.and.arrow.down.right", action: showFullPreview)
        case .open:
            Button("card.open", systemImage: "photo.badge.plus", action: open)
        case .save, .close, .more:
            EmptyView()
        }
    }
}

private struct CardFilmstrip: View {
    @Bindable var session: CardSession
    let preview: CardPreviewState
    let zoom: Namespace.ID
    let processing: Bool
    var allowsPreviewOverflow = false
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        ZStack {
            photoPages
                .modifier(ProcessingVeil(active: processing, pulse: preview.isRendering))
            if session.documents.count > 1 {
                HStack {
                    CircularIconButton("card.previous", systemImage: "chevron.left") { move(-1) }
                        .disabled(selectedIndex == 0)
                    Spacer()
                    CircularIconButton("card.next", systemImage: "chevron.right") { move(1) }
                        .disabled(selectedIndex == session.documents.count - 1)
                }
                .padding(.horizontal, 8)
                .frame(maxHeight: .infinity)
                Text("card.photo.position \(selectedIndex + 1) \(session.documents.count)")
                    .font(.caption.monospacedDigit())
                    .contentTransition(reduceMotion ? .opacity : .identity)
                    .animation(reduceMotion ? .easeInOut(duration: Double(PhotoMotionTokens.reducedFadeMillis) / 1000) : nil,
                               value: selectedIndex)
                    .padding(.horizontal, 10).padding(.vertical, 5)
                    .background(.thinMaterial, in: .capsule)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
                    .padding(.bottom, 8)
            }
        }
    }

    private var photoPages: some View {
        ScrollView(.horizontal) {
            LazyHStack(spacing: 0) {
                ForEach(Array(session.documents.enumerated()), id: \.element.id) { index, document in
                    Group {
                        if index == selectedIndex || (!allowsPreviewOverflow && abs(index - selectedIndex) == 1) {
                            CardPreviewSurface(document: document, controls: preview, zoom: zoom, session: session)
                        } else {
                            Color.clear
                        }
                    }
                    .aspectRatio(CGFloat(document.metadata.width) / CGFloat(document.metadata.height), contentMode: .fit)
                    .containerRelativeFrame(.horizontal)
                    .frame(maxHeight: .infinity)
                    .accessibilityHidden(document.id != session.selectedID)
                    .id(document.id)
                }
            }
            .frame(maxHeight: .infinity)
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: Binding(get: { session.selectedID }, set: { id in
#if os(iOS)
            if let id, session.documents.contains(where: { $0.id == id }) { select(id) }
#endif
        }))
        .scrollIndicators(.hidden)
#if os(macOS)
        .scrollClipDisabled(allowsPreviewOverflow)
        .scrollDisabled(true) // The existing arrow controls own desktop paging.
#endif
    }

    private var selectedIndex: Int { session.documents.firstIndex { $0.id == session.selectedID } ?? 0 }

    private func select(_ id: UUID) {
        guard id != session.selectedID else { return }
        preview.finishLivePlayback()
        preview.original = false
        session.selectedID = id
    }

    private func move(_ amount: Int) {
        let next = selectedIndex + amount
        guard session.documents.indices.contains(next) else { return }
#if os(macOS)
        let duration = Double(PhotoMotionTokens.controlMillis) / 1000
#else
        let duration = 0.24
#endif
        withAnimation(reduceMotion ? nil : .easeInOut(duration: duration)) {
            select(session.documents[next].id)
        }
    }
}
