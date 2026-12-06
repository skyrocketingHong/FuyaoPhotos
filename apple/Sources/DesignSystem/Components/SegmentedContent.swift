import SwiftUI

struct SegmentedContent<Leading: View, Trailing: View>: View {
    let showsTrailing: Bool
    var movesContent = true
    var movesAccessibilityFocus = true
    @ViewBuilder let leading: () -> Leading
    @ViewBuilder let trailing: () -> Trailing

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.layoutDirection) private var layoutDirection
    @AccessibilityFocusState private var focusedPane: Pane?

    private enum Pane: Hashable { case leading, trailing }

    private var duration: Double {
        let phoneDuration = Double(PhotoMotionTokens.tabMillis) / 1000
#if os(macOS)
        return phoneDuration * 2 / 3
#else
        return phoneDuration
#endif
    }

    var body: some View {
        ZStack {
            pane(.leading, active: !showsTrailing, content: leading)
            pane(.trailing, active: showsTrailing, content: trailing)
        }
        .clipped()
        .onChange(of: showsTrailing) { _, showsTrailing in
            if movesAccessibilityFocus { focusedPane = showsTrailing ? .trailing : .leading }
        }
    }

    private func pane<Content: View>(_ pane: Pane, active: Bool, content: () -> Content) -> some View {
        let slides = movesContent && !reduceMotion
        let fade = Double(PhotoMotionTokens.reducedFadeMillis) / 1000
        let fadeAnimation = slides
            ? Animation.easeInOut(duration: duration * (active ? 0.5 : 0.3)).delay(active ? duration * 0.5 : 0)
            : Animation.easeInOut(duration: fade)
#if os(macOS)
        let distance: CGFloat = 24
#else
        let distance: CGFloat = 36
#endif
        let direction: CGFloat = (pane == .trailing ? 1 : -1) * (layoutDirection == .leftToRight ? 1 : -1)

        return content()
            .disabled(!active)
            .allowsHitTesting(active)
            .accessibilityElement(children: .contain)
            .accessibilityHidden(!active)
            .accessibilityFocused($focusedPane, equals: pane)
            .opacity(active ? 1 : 0)
            .animation(fadeAnimation, value: active)
            .offset(x: slides && !active ? direction * distance : 0)
            .animation(slides ? .easeInOut(duration: duration) : nil, value: active)
            .zIndex(active ? 1 : 0)
    }
}
