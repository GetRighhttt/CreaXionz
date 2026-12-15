//
//  CanvasNavigationTouchObserver.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/14/26.
//

import UIKit
import UIKit.UIGestureRecognizerSubclass

/// Passively tracks a complete physical touch sequence, including after scroll/pinch cancels UIView delivery.
/// It never recognizes, delays delivery, prevents another recognizer, or permits another to prevent it.
/// The viewport uses its count only to release navigation suppression, never to block normal one-finger drawing.
final class CanvasNavigationTouchObserver: UIGestureRecognizer {
    private var trackedTouches: Set<UITouch> = []
    var onTouchCountChange: (Int) -> Void = { _ in }

    init() {
        super.init(target: nil, action: nil)
        cancelsTouchesInView = false
        delaysTouchesBegan = false
        delaysTouchesEnded = false
    }

    override func canPrevent(_ preventedGestureRecognizer: UIGestureRecognizer) -> Bool { false }
    override func canBePrevented(by preventingGestureRecognizer: UIGestureRecognizer) -> Bool { false }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent) {
        trackedTouches.formUnion(touches)
        onTouchCountChange(trackedTouches.count)
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent) {
        finish(touches)
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent) {
        finish(touches)
    }

    private func finish(_ touches: Set<UITouch>) {
        trackedTouches.subtract(touches)
        onTouchCountChange(trackedTouches.count)
        // Enter a terminal state only after all touches end; reset stops updates for unfinished touches.
        if trackedTouches.isEmpty { state = .failed }
    }

    override func reset() {
        super.reset()
        trackedTouches.removeAll()
        onTouchCountChange(0)
    }
}
