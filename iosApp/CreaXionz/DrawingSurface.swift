//
//  DrawingSurface.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/5/26.
//

import SwiftUI
import UIKit

struct DrawingSurface: UIViewRepresentable {
    let canvas: DrawingCanvasState
    let tool: DrawingTool
    let documentSize: CGSize
    var isNavigating = false
    var obscuredInsets: UIEdgeInsets = .zero
    var viewportRequest: CanvasViewportRequest? = nil
    var onViewportChange: (CanvasViewportStatus) -> Void = { _ in }
    let onBegin: (CGPoint) -> Void
    let onMove: ([CGPoint]) -> Void
    let onEnd: (CGPoint) -> Void
    let onCancel: () -> Void

    func makeUIView(context: Context) -> DrawingViewportView {
        DrawingViewportView()
    }

    func updateUIView(_ view: DrawingViewportView, context: Context) {
        view.configure(
            canvas: canvas, tool: tool, documentSize: documentSize,
            isNavigating: isNavigating, obscuredInsets: obscuredInsets,
            viewportRequest: viewportRequest, onViewportChange: onViewportChange,
            onBegin: onBegin, onMove: onMove, onEnd: onEnd, onCancel: onCancel
        )
    }
}

/// Owns the microscope's transient scroll/zoom state; the drawing remains in fixed document coordinates.
final class DrawingViewportView: UIView, UIScrollViewDelegate {
    private let scrollView = UIScrollView()
    private let documentView = DrawingDocumentInputView()
    private let imageView = UIImageView()
    private let touchObserver = CanvasNavigationTouchObserver()
    private var canvas = DrawingCanvasState()
    private var previousCanvas: DrawingCanvasState?
    private var fillStartedAt: CFTimeInterval = 0
    private var documentSize = CGSize.zero
    private var obscuredInsets = UIEdgeInsets.zero
    private var fitScale: CGFloat = 1
    private var priorUsableRect = CGRect.zero
    private var priorViewportSize = CGSize.zero
    private var layoutNeedsFit = true
    private var isUpdatingLayout = false
    private var handMode = false
    private var spaceHeld = false
    private var lastRequestID: Int?
    private var displayLink: CADisplayLink?
    private let frameTarget = DrawingViewportFrameTarget()
    private var needsFrame = false
    private var statusScheduled = false
    private var lastReportedStatus: CanvasViewportStatus?
    private var onViewportChange: (CanvasViewportStatus) -> Void = { _ in }

    override var canBecomeFirstResponder: Bool { true }

    /// Converts viewport coordinates into the unchanged logical drawing coordinate space.
    func documentPoint(at viewportPoint: CGPoint) -> CGPoint {
        documentView.convert(viewportPoint, from: self)
    }

    /// Converts a logical drawing point into its current onscreen position after zoom and pan.
    func viewportPoint(for documentPoint: CGPoint) -> CGPoint {
        documentView.convert(documentPoint, to: self)
    }

    /// The unobscured region expressed in document coordinates, including any paper margins at Fit.
    var visibleDocumentRect: CGRect { documentView.convert(usableRect, from: self) }

    /// Synchronous state for native controls and integration verification; SwiftUI reports are deferred.
    var currentViewportStatus: CanvasViewportStatus {
        let relative = scrollView.zoomScale / max(fitScale, 0.0001)
        return CanvasViewportStatus(
            magnification: (relative * 100).rounded() / 100,
            isAtFit: abs(relative - 1) < 0.001
        )
    }

    init() {
        super.init(frame: .zero)
        clipsToBounds = true
        scrollView.delegate = self
        scrollView.contentInsetAdjustmentBehavior = .never
        scrollView.bounces = false
        scrollView.bouncesZoom = false
        scrollView.showsVerticalScrollIndicator = false
        scrollView.showsHorizontalScrollIndicator = false
        scrollView.delaysContentTouches = false
        scrollView.canCancelContentTouches = true
        scrollView.panGestureRecognizer.minimumNumberOfTouches = 2
        scrollView.panGestureRecognizer.allowedTouchTypes = [
            NSNumber(value: UITouch.TouchType.direct.rawValue),
            NSNumber(value: UITouch.TouchType.indirectPointer.rawValue)
        ]
        scrollView.panGestureRecognizer.allowedScrollTypesMask = .all
        scrollView.panGestureRecognizer.addTarget(self, action: #selector(navigationGestureChanged(_:)))
        scrollView.pinchGestureRecognizer?.addTarget(self, action: #selector(navigationGestureChanged(_:)))
        touchObserver.onTouchCountChange = { [weak self] count in
            self?.documentView.updatePhysicalTouchCount(count)
        }
        scrollView.addGestureRecognizer(touchObserver)
        scrollView.addSubview(documentView)
        addSubview(scrollView)
        imageView.isUserInteractionEnabled = false
        imageView.contentMode = .scaleToFill
        addSubview(imageView)
        frameTarget.owner = self
        documentView.navigationIsActive = { [weak self] in self?.isNavigationActive ?? false }
        documentView.pointerDidBegin = { [weak self] in self?.becomeFirstResponder() }
        documentView.viewportView = self
        configureAccessibility()
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Use init() to create the drawing viewport.") }

    func configure(
        canvas updated: DrawingCanvasState,
        tool: DrawingTool,
        documentSize updatedSize: CGSize,
        isNavigating: Bool,
        obscuredInsets updatedInsets: UIEdgeInsets,
        viewportRequest: CanvasViewportRequest?,
        onViewportChange: @escaping (CanvasViewportStatus) -> Void,
        onBegin: @escaping (CGPoint) -> Void,
        onMove: @escaping ([CGPoint]) -> Void,
        onEnd: @escaping (CGPoint) -> Void,
        onCancel: @escaping () -> Void
    ) {
        documentView.onBegin = onBegin
        documentView.onMove = onMove
        documentView.onEnd = onEnd
        documentView.onCancel = onCancel
        self.onViewportChange = onViewportChange
        if documentView.tool != tool { documentView.cancelCurrentInput() }
        documentView.tool = tool
        if updated.fillRevision != canvas.fillRevision {
            previousCanvas = UIAccessibility.isReduceMotionEnabled ? nil : canvas
            fillStartedAt = CACurrentMediaTime()
        }
        canvas = updated
        if updatedSize != documentSize, updatedSize.width > 0, updatedSize.height > 0 {
            documentView.cancelCurrentInput()
            documentSize = updatedSize
            scrollView.setZoomScale(1, animated: false)
            documentView.frame = CGRect(origin: .zero, size: updatedSize)
            scrollView.contentSize = updatedSize
            layoutNeedsFit = true
        }
        if obscuredInsets != updatedInsets {
            obscuredInsets = updatedInsets
            setNeedsLayout()
        }
        handMode = isNavigating
        updateNavigationMode()
        setNeedsLayout()
        layoutIfNeeded()
        if let viewportRequest, viewportRequest.id != lastRequestID {
            lastRequestID = viewportRequest.id
            perform(viewportRequest.action)
        }
        requestFrame()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard !isUpdatingLayout else { return }
        let usable = usableRect
        let changed = priorViewportSize != bounds.size || priorUsableRect != usable || layoutNeedsFit
        imageView.frame = bounds
        guard changed, let newFit = CanvasViewportGeometry.fitScale(document: documentSize, usable: usable.size) else {
            scrollView.frame = bounds
            return
        }
        let wasAtFit = layoutNeedsFit || abs(scrollView.zoomScale - fitScale) < 0.0001
        let relativeZoom = scrollView.zoomScale / max(fitScale, 0.0001)
        let oldCenter = documentView.convert(CGPoint(x: priorUsableRect.midX, y: priorUsableRect.midY), from: self)
        isUpdatingLayout = true
        scrollView.frame = bounds
        fitScale = newFit
        scrollView.minimumZoomScale = newFit
        scrollView.maximumZoomScale = newFit * 6
        scrollView.setZoomScale(wasAtFit ? newFit : min(newFit * relativeZoom, newFit * 6), animated: false)
        updateCenteringInsets()
        if wasAtFit {
            scrollView.setContentOffset(CGPoint(x: -scrollView.contentInset.left, y: -scrollView.contentInset.top), animated: false)
        } else {
            center(on: oldCenter)
        }
        priorViewportSize = bounds.size
        priorUsableRect = usable
        layoutNeedsFit = false
        isUpdatingLayout = false
        requestFrame()
        reportStatus()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window == nil {
            documentView.cancelCurrentInput()
            displayLink?.invalidate()
            displayLink = nil
        } else {
            becomeFirstResponder()
            requestFrame()
        }
    }

    func viewForZooming(in scrollView: UIScrollView) -> UIView? { documentView }

    func scrollViewDidScroll(_ scrollView: UIScrollView) { requestFrame() }

    func scrollViewDidZoom(_ scrollView: UIScrollView) {
        guard !isUpdatingLayout else { return }
        updateCenteringInsets()
        requestFrame()
        reportStatus()
    }

    func scrollViewWillBeginDragging(_ scrollView: UIScrollView) { documentView.cancelForNavigation() }
    func scrollViewWillBeginZooming(_ scrollView: UIScrollView, with view: UIView?) { documentView.cancelForNavigation() }

    func scrollViewDidEndDragging(_ scrollView: UIScrollView, willDecelerate decelerate: Bool) {
        documentView.finishNavigationIfPossible()
    }

    func scrollViewDidEndDecelerating(_ scrollView: UIScrollView) {
        documentView.finishNavigationIfPossible()
    }

    func scrollViewDidEndZooming(_ scrollView: UIScrollView, with view: UIView?, atScale scale: CGFloat) {
        constrainOffset()
        documentView.finishNavigationIfPossible()
        reportStatus()
    }

    private var usableRect: CGRect {
        CanvasViewportGeometry.usableRect(viewport: bounds.size, obscured: viewportInsets)
    }

    private var viewportInsets: CanvasViewportInsets {
        CanvasViewportGeometry.sanitizedInsets(
            viewport: bounds.size,
            obscured: CanvasViewportInsets(
                top: obscuredInsets.top, left: obscuredInsets.left,
                bottom: obscuredInsets.bottom, right: obscuredInsets.right
            )
        )
    }

    private var isNavigationActive: Bool {
        let pan = scrollView.panGestureRecognizer.state
        let pinch = scrollView.pinchGestureRecognizer?.state
        return handMode || spaceHeld || scrollView.isDecelerating || pan == .began || pan == .changed || pinch == .began || pinch == .changed
    }

    private func updateNavigationMode() {
        let navigating = handMode || spaceHeld
        documentView.handMode = navigating
        scrollView.panGestureRecognizer.minimumNumberOfTouches = navigating ? 1 : 2
        documentView.accessibilityHint = navigating
            ? String(localized: "Drag to move around the drawing. Use Fit to see the whole canvas.")
            : String(localized: "Draw with one finger or Pencil. Use two fingers to zoom and move around the canvas.")
        if navigating {
            documentView.cancelForNavigation()
        } else {
            documentView.finishNavigationIfPossible()
        }
    }

    /// Scroll-wheel/trackpad events can have zero touches; recognition state is sufficient here.
    /// Do not read location(ofTouch:) from this callback.
    @objc private func navigationGestureChanged(_ recognizer: UIGestureRecognizer) {
        if recognizer.state == .began || recognizer.state == .changed {
            documentView.cancelForNavigation()
        } else {
            documentView.finishNavigationIfPossible()
        }
        requestFrame()
    }

    /// Insets center a smaller document and reserve space occupied by the floating tools.
    /// Larger zoomed content keeps those tool insets so every document edge can be uncovered.
    private func updateCenteringInsets() {
        let insets = CanvasViewportGeometry.centeredInsets(
            content: CGSize(width: documentSize.width * scrollView.zoomScale, height: documentSize.height * scrollView.zoomScale),
            usable: usableRect.size, obscured: viewportInsets
        )
        let value = UIEdgeInsets(top: insets.top, left: insets.left, bottom: insets.bottom, right: insets.right)
        if scrollView.contentInset != value { scrollView.contentInset = value }
    }

    /// Preserves the viewed document center through resize or button-driven magnification.
    private func center(on point: CGPoint) {
        let proposed = CGPoint(
            x: point.x * scrollView.zoomScale - usableRect.midX,
            y: point.y * scrollView.zoomScale - usableRect.midY
        )
        scrollView.setContentOffset(constrained(proposed), animated: false)
    }

    private func constrained(_ proposed: CGPoint) -> CGPoint {
        let insets = scrollView.contentInset
        return CanvasViewportGeometry.constrainedOffset(
            proposed, content: scrollView.contentSize, viewport: bounds.size,
            insets: CanvasViewportInsets(top: insets.top, left: insets.left, bottom: insets.bottom, right: insets.right)
        )
    }

    private func constrainOffset() { scrollView.setContentOffset(constrained(scrollView.contentOffset), animated: false) }

    private func perform(_ action: CanvasViewportRequest.Action) {
        guard documentSize.width > 0, documentSize.height > 0, fitScale > 0 else { return }
        documentView.cancelCurrentInput()
        switch action {
        case .fit:
            scrollView.setZoomScale(fitScale, animated: false)
            updateCenteringInsets()
            scrollView.setContentOffset(CGPoint(x: -scrollView.contentInset.left, y: -scrollView.contentInset.top), animated: false)
        case .zoomIn, .zoomOut:
            let centerPoint = documentView.convert(CGPoint(x: usableRect.midX, y: usableRect.midY), from: self)
            let factor: CGFloat = action == .zoomIn ? 1.5 : 1 / 1.5
            let scale = min(max(scrollView.zoomScale * factor, fitScale), fitScale * 6)
            scrollView.setZoomScale(scale, animated: false)
            updateCenteringInsets()
            center(on: centerPoint)
        case .panLeft, .panRight, .panUp, .panDown:
            var proposed = scrollView.contentOffset
            if action == .panLeft { proposed.x -= usableRect.width * 0.6 }
            if action == .panRight { proposed.x += usableRect.width * 0.6 }
            if action == .panUp { proposed.y -= usableRect.height * 0.6 }
            if action == .panDown { proposed.y += usableRect.height * 0.6 }
            scrollView.setContentOffset(constrained(proposed), animated: false)
        }
        requestFrame()
        reportStatus()
    }

    /// Coalesces drawing and navigation invalidations onto display frames without caching a scaled document.
    private func requestFrame() {
        needsFrame = true
        guard window != nil else { return }
        if displayLink == nil {
            let link = CADisplayLink(target: frameTarget, selector: #selector(DrawingViewportFrameTarget.tick))
            link.add(to: .main, forMode: .common)
            displayLink = link
        }
        displayLink?.isPaused = false
    }

    fileprivate func displayFrame() {
        let progress = min(1, max(0, CGFloat((CACurrentMediaTime() - fillStartedAt) / BackgroundFillMotion.duration)))
        guard needsFrame || previousCanvas != nil else { displayLink?.isPaused = true; return }
        needsFrame = false
        let origin = documentView.convert(CGPoint.zero, to: self)
        if let image = CanvasViewportRenderer.image(
            canvas: canvas, previousCanvas: previousCanvas, fillProgress: progress,
            documentSize: documentSize, viewportSize: bounds.size, origin: origin,
            zoom: scrollView.zoomScale, displayScale: window?.screen.scale ?? contentScaleFactor
        ) {
            imageView.image = UIImage(cgImage: image)
        }
        if progress >= 1 { previousCanvas = nil }
        if previousCanvas == nil && !needsFrame { displayLink?.isPaused = true }
    }

    /// SwiftUI bindings are updated after updateUIView/layout has returned, with repeated reports coalesced.
    private func reportStatus() {
        guard !statusScheduled else { return }
        statusScheduled = true
        DispatchQueue.main.async { [weak self] in
            guard let self else { return }
            self.statusScheduled = false
            let status = self.currentViewportStatus
            guard status != self.lastReportedStatus else { return }
            self.lastReportedStatus = status
            self.documentView.accessibilityValue = String(format: "%.1f×", Double(status.magnification))
            self.onViewportChange(status)
        }
    }

    private func configureAccessibility() {
        documentView.accessibilityCustomActions = [
            UIAccessibilityCustomAction(name: String(localized: "Fit entire canvas"), target: self, selector: #selector(viewportAccessibilityFit)),
            UIAccessibilityCustomAction(name: String(localized: "Zoom in"), target: self, selector: #selector(viewportAccessibilityZoomIn)),
            UIAccessibilityCustomAction(name: String(localized: "Zoom out"), target: self, selector: #selector(viewportAccessibilityZoomOut)),
            UIAccessibilityCustomAction(name: String(localized: "Move view left"), target: self, selector: #selector(viewportAccessibilityPanLeft)),
            UIAccessibilityCustomAction(name: String(localized: "Move view right"), target: self, selector: #selector(viewportAccessibilityPanRight)),
            UIAccessibilityCustomAction(name: String(localized: "Move view up"), target: self, selector: #selector(viewportAccessibilityPanUp)),
            UIAccessibilityCustomAction(name: String(localized: "Move view down"), target: self, selector: #selector(viewportAccessibilityPanDown))
        ]
    }

    @objc private func viewportAccessibilityFit() -> Bool { perform(.fit); return true }
    @objc private func viewportAccessibilityZoomIn() -> Bool { perform(.zoomIn); return true }
    @objc private func viewportAccessibilityZoomOut() -> Bool { perform(.zoomOut); return true }
    @objc private func viewportAccessibilityPanLeft() -> Bool { perform(.panLeft); return true }
    @objc private func viewportAccessibilityPanRight() -> Bool { perform(.panRight); return true }
    @objc private func viewportAccessibilityPanUp() -> Bool { perform(.panUp); return true }
    @objc private func viewportAccessibilityPanDown() -> Bool { perform(.panDown); return true }

    override func pressesBegan(_ presses: Set<UIPress>, with event: UIPressesEvent?) {
        if presses.contains(where: { $0.key?.keyCode == .keyboardSpacebar }) {
            spaceHeld = true
            updateNavigationMode()
        } else {
            super.pressesBegan(presses, with: event)
        }
    }

    override func pressesEnded(_ presses: Set<UIPress>, with event: UIPressesEvent?) {
        if presses.contains(where: { $0.key?.keyCode == .keyboardSpacebar }) {
            spaceHeld = false
            updateNavigationMode()
        } else {
            super.pressesEnded(presses, with: event)
        }
    }

    override func pressesCancelled(_ presses: Set<UIPress>, with event: UIPressesEvent?) {
        spaceHeld = false
        updateNavigationMode()
        super.pressesCancelled(presses, with: event)
    }

    deinit { displayLink?.invalidate() }
}

private final class DrawingViewportFrameTarget: NSObject {
    weak var owner: DrawingViewportView?
    @objc func tick() { owner?.displayFrame() }
}

/// Receives native document-coordinate samples. Multi-touch navigation cancels transient drawing once.
private final class DrawingDocumentInputView: UIView {
    var tool = DrawingTool.brush
    var handMode = false
    weak var viewportView: UIView?
    var navigationIsActive: () -> Bool = { false }
    var pointerDidBegin: () -> Void = {}
    var onBegin: ((CGPoint) -> Void)?
    var onMove: (([CGPoint]) -> Void)?
    var onEnd: ((CGPoint) -> Void)?
    var onCancel: (() -> Void)?
    private var touchesDown: Set<UITouch> = []
    private var activeTouch: UITouch?
    private var pendingFill: CGPoint?
    private var initialViewportPoint = CGPoint.zero
    private var navigationSequence = CanvasNavigationSequence()

    init() {
        super.init(frame: .zero)
        isMultipleTouchEnabled = true
        backgroundColor = .clear
        isAccessibilityElement = true
        accessibilityLabel = String(localized: "Drawing canvas")
        accessibilityTraits.insert(.allowsDirectInteraction)
        accessibilityDirectTouchOptions = .requiresActivation
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Use init() to create the drawing input view.") }

    func cancelCurrentInput() {
        if activeTouch != nil && pendingFill == nil { onCancel?() }
        activeTouch = nil
        pendingFill = nil
    }

    /// Cancels a provisional stroke once, then blocks drawing until the navigation touch sequence ends.
    /// Fill has not committed at this point, so a second finger cannot accidentally change the background.
    func cancelForNavigation() {
        cancelCurrentInput()
        navigationSequence.beginNavigation()
    }

    func updatePhysicalTouchCount(_ count: Int) {
        navigationSequence.updatePhysicalTouchCount(count)
        finishNavigationIfPossible()
    }

    func finishNavigationIfPossible() {
        navigationSequence.finishIfPossible(
            rawTouchesAreEmpty: touchesDown.isEmpty,
            nativeNavigationIsActive: navigationIsActive()
        )
    }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        pointerDidBegin()
        touchesDown.formUnion(touches)
        guard touchesDown.count == 1, !handMode, !navigationIsActive(), !navigationSequence.suppressesDrawing else {
            cancelForNavigation()
            return
        }
        guard activeTouch == nil, let touch = touches.first else { return }
        activeTouch = touch
        initialViewportPoint = touch.location(in: viewportView)
        let point = touch.location(in: self)
        if tool == .fill {
            pendingFill = point
        } else {
            onBegin?(point)
        }
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        guard let touch = activeTouch, touches.contains(touch), !navigationSequence.suppressesDrawing else { return }
        if pendingFill != nil {
            let point = touch.location(in: viewportView)
            if hypot(point.x - initialViewportPoint.x, point.y - initialViewportPoint.y) > 10 {
                pendingFill = nil
                activeTouch = nil
            }
            return
        }
        let samples = event?.coalescedTouches(for: touch) ?? [touch]
        onMove?(samples.map { $0.location(in: self) })
    }

    /// Fill commits only when a single pointer finishes a stationary tap inside the document.
    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        touchesDown.subtract(touches)
        if let touch = activeTouch, touches.contains(touch), !navigationSequence.suppressesDrawing {
            let point = touch.location(in: self)
            if pendingFill != nil {
                if bounds.contains(point) { onBegin?(point); onEnd?(point) }
            } else {
                onEnd?(point)
            }
            activeTouch = nil
            pendingFill = nil
        }
        finishNavigationIfPossible()
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        touchesDown.subtract(touches)
        cancelCurrentInput()
        finishNavigationIfPossible()
    }
}
