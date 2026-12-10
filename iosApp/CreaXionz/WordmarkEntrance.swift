import SwiftUI
import UIKit.UIGestureRecognizerSubclass

struct EditorWordmark: View {
    var body: some View {
        Text("CreaXionz")
            .font(.system(.title3, design: .rounded, weight: .heavy))
    }
}

struct WordmarkBounds: PreferenceKey {
    static let defaultValue: Anchor<CGRect>? = nil

    static func reduce(value: inout Anchor<CGRect>?, nextValue: () -> Anchor<CGRect>?) {
        value = nextValue() ?? value
    }
}

struct WordmarkEntrance: View {
    static let startingScale: CGFloat = 1.8

    @Environment(\.scenePhase) private var scenePhase
    let destination: CGRect
    let viewport: CGSize
    let backdrop: Color
    let onStart: () -> Bool
    let onFinish: () -> Void
    @State private var playing = false

    var body: some View {
        KeyframeAnimator(initialValue: WordmarkEntranceMotion(), trigger: playing) { motion in
            let distance = motion.remainingDistance
            ZStack {
                backdrop.opacity(motion.backdropOpacity)
                EditorWordmark()
                    .fixedSize()
                    .scaleEffect(1 + (Self.startingScale - 1) * distance)
                    .position(
                        x: destination.midX + (viewport.width / 2 - destination.midX) * distance + motion.rattle,
                        y: destination.midY + (viewport.height / 2 - destination.midY) * distance
                    )
            }
        } keyframes: { _ in
            WordmarkEntranceKeyframes()
        }
        .background { WordmarkTouchObserver(onTouch: onFinish) }
        .task(id: scenePhase) {
            guard scenePhase == .active, onStart() else { return }
            do {
                try await Task.sleep(for: WordmarkEntranceTiming.centeredHold)
                playing = true
                try await Task.sleep(for: WordmarkEntranceTiming.travelDuration)
                onFinish()
            } catch {
                // The editor settles the title when the scene becomes inactive.
            }
        }
    }
}

// Observe the first touch at the window without competing with canvas or button gestures.
private struct WordmarkTouchObserver: UIViewRepresentable {
    let onTouch: () -> Void

    func makeUIView(context: Context) -> ObserverView {
        let view = ObserverView()
        view.recognizer.onTouch = onTouch
        return view
    }

    func updateUIView(_ view: ObserverView, context: Context) {
        view.recognizer.onTouch = onTouch
    }

    static func dismantleUIView(_ view: ObserverView, coordinator: ()) {
        view.detach()
    }

    final class ObserverView: UIView {
        let recognizer = TouchBeginningRecognizer()
        private weak var observedWindow: UIWindow?

        override func didMoveToWindow() {
            super.didMoveToWindow()
            detach()
            observedWindow = window
            window?.addGestureRecognizer(recognizer)
        }

        func detach() {
            observedWindow?.removeGestureRecognizer(recognizer)
            observedWindow = nil
        }
    }

    final class TouchBeginningRecognizer: UIGestureRecognizer {
        var onTouch: (() -> Void)?

        override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
            state = .failed
            onTouch?()
        }
    }
}
