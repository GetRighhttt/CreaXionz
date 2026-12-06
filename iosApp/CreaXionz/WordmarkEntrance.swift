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
    private static let centeredHold = Duration.milliseconds(480)
    private static let glideDuration = 0.42
    private static let landingDuration = 0.21

    @Environment(\.scenePhase) private var scenePhase
    let destination: CGRect
    let viewport: CGSize
    let backdrop: Color
    let onStart: () -> Bool
    let onFinish: () -> Void
    @State private var playing = false

    private struct Motion {
        var progress: CGFloat = 0
        var rattle: CGFloat = 0
        var backdropOpacity: Double = 1
    }

    var body: some View {
        KeyframeAnimator(initialValue: Motion(), trigger: playing) { motion in
            // Match the Android deceleration curve for the glide.
            let remaining = 1 - motion.progress
            let distance = remaining * remaining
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
            KeyframeTrack(\.progress) {
                LinearKeyframe(1, duration: Self.glideDuration)
            }
            KeyframeTrack(\.rattle) {
                LinearKeyframe(0, duration: Self.glideDuration)
                CubicKeyframe(10, duration: 0.035, startVelocity: 0, endVelocity: 0)
                CubicKeyframe(-8, duration: 0.05, startVelocity: 0, endVelocity: 0)
                CubicKeyframe(4, duration: 0.055, startVelocity: 0, endVelocity: 0)
                CubicKeyframe(0, duration: 0.07, startVelocity: 0, endVelocity: 0)
            }
            KeyframeTrack(\.backdropOpacity) {
                LinearKeyframe(1, duration: 0.17)
                LinearKeyframe(0, duration: 0.15)
            }
        }
        .background { WordmarkTouchObserver(onTouch: onFinish) }
        .task(id: scenePhase) {
            guard scenePhase == .active, onStart() else { return }
            do {
                try await Task.sleep(for: Self.centeredHold)
                playing = true
                try await Task.sleep(for: .seconds(Self.glideDuration + Self.landingDuration))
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
