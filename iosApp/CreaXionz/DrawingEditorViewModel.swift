//
//  DrawingEditorViewModel.swift
//  CreaXionz
//
//  Created by Stefan Bayne on 12/5/26.
//

import DrawingShared
import ImageIO
import PhotosUI
import SwiftUI

/// Owns stroke history, photo loading, and PNG export while publishing display-ready canvas state.
@MainActor
@Observable
final class DrawingEditorViewModel {
    private(set) var state = DrawingEditorState()
    @ObservationIgnored private let savedColorsKey = "savedBrushColors"

    @ObservationIgnored private let engine = DrawingEngine()
    @ObservationIgnored private var renderedCommandCount = 0
    @ObservationIgnored private let taskScope = ViewModelTaskScope()
    @ObservationIgnored private var photoTask: Task<Void, Never>?
    @ObservationIgnored private var exportTask: Task<Void, Never>?

    init() {
        state.savedColors = (UserDefaults.standard.array(forKey: savedColorsKey) as? [NSNumber])?
            .map { BrushColor.custom($0.uint32Value) } ?? []
    }

    func selectColor(_ color: BrushColor) {
        state.selectedColor = color
        if state.tool == .eraser { state.tool = .brush }
    }

    func saveColor(_ color: BrushColor) {
        guard !BrushColor.palette.contains(color), !state.savedColors.contains(color) else {
            state.selectedColor = color
            if state.tool == .eraser { state.tool = .brush }
            return
        }
        state.savedColors.append(color)
        state.selectedColor = color
        if state.tool == .eraser { state.tool = .brush }
        persistColors()
    }

    func removeColor(_ color: BrushColor) {
        state.savedColors.removeAll { $0 == color }
        if state.selectedColor == color { state.selectedColor = BrushColor.palette[0] }
        persistColors()
    }

    func setColorBlending(_ enabled: Bool) {
        state.blendsColors = enabled
    }

    private func persistColors() {
        UserDefaults.standard.set(state.savedColors.map(\.id), forKey: savedColorsKey)
    }

    func selectBrushSize(_ size: BrushSize) {
        state.brushSize = size
        state.tool = .brush
    }

    func selectTool(_ tool: DrawingTool) {
        state.tool = tool
    }

    func selectEraserSize(_ size: EraserSize) {
        state.eraserSize = size
        state.tool = .eraser
    }

    func beginStroke(at point: CGPoint) {
        if state.tool == .fill {
            let fill = BackgroundFill(point: point, color: state.selectedColor.id)
            if state.canvas.background == nil {
                applyBackgroundFill(fill, replacingPhoto: false)
            } else {
                state.pendingBackgroundFill = fill
            }
            return
        }
        renderedCommandCount = 0
        engine.beginStroke(
            x: Float(point.x),
            y: Float(point.y),
            colorArgb: state.tool == .eraser ? 0 : state.blendsColors
                ? Int32(bitPattern: 0x80000000 | state.selectedColor.id)
                : state.selectedColor.argb,
            width: Float(state.tool == .eraser ? state.eraserSize.rawValue : state.brushSize.rawValue)
        )
        updateActiveStroke()
    }

    func moveStroke(through points: [CGPoint]) {
        for point in points {
            engine.moveStroke(x: Float(point.x), y: Float(point.y))
        }
        updateActiveStroke()
    }

    func endStroke(at point: CGPoint) {
        guard let stroke = engine.activeStroke else { return }
        engine.endStroke(x: Float(point.x), y: Float(point.y))
        state.canvas.strokes.append(Self.renderStroke(stroke, commands: stroke.commands))
        state.canvas.activeStroke = nil
        updateHistoryControls()
    }

    func cancelStroke() {
        engine.cancelStroke()
        state.canvas.activeStroke = nil
    }

    func completeBackgroundFill(replacingPhoto: Bool) {
        guard let fill = state.pendingBackgroundFill else { return }
        state.pendingBackgroundFill = nil
        applyBackgroundFill(fill, replacingPhoto: replacingPhoto)
    }

    func cancelBackgroundFill() {
        state.pendingBackgroundFill = nil
    }

    func removeBackgroundFill() {
        guard state.canvas.backgroundColor != DrawingCanvasState.paperColor else { return }
        state.canvas.backgroundColor = DrawingCanvasState.paperColor
        state.canvas.fillRevision += 1
    }

    private func applyBackgroundFill(_ fill: BackgroundFill, replacingPhoto: Bool) {
        if replacingPhoto { state.canvas.background = nil }
        state.canvas.backgroundColor = fill.color
        state.canvas.fillOrigin = fill.point
        state.canvas.fillRevision += 1
    }

    func undo() {
        guard engine.canUndo else { return }
        engine.undo()
        state.canvas.strokes.removeLast()
        updateHistoryControls()
    }

    func redo() {
        guard engine.canRedo else { return }
        engine.redo()
        if let stroke = engine.strokes.last {
            state.canvas.strokes.append(Self.renderStroke(stroke, commands: stroke.commands))
        }
        updateHistoryControls()
    }

    func clear() {
        engine.clear()
        state.canvas.strokes.removeAll()
        state.canvas.activeStroke = nil
        updateHistoryControls()
    }

    func loadSampleBackground() {
        state.canvas.background = UIImage(resource: .welcomeSample)
    }

    func loadBackground(_ item: PhotosPickerItem) {
        photoTask?.cancel()
        state.isLoadingPhoto = true

        photoTask = Task.scoped(
            to: taskScope,
            operation: {
                guard let data = try await item.loadTransferable(type: Data.self) else {
                    throw CocoaError(.fileReadCorruptFile)
                }
                try Task.checkCancellation()
                guard let image = await Self.decodePhoto(data) else {
                    throw CocoaError(.fileReadCorruptFile)
                }
                return image
            },
            onSuccess: { [weak self] image in
                self?.state.canvas.background = image
                self?.state.isLoadingPhoto = false
            },
            onFailure: { [weak self] _ in
                self?.state.notice = .backgroundFailed
                self?.state.isLoadingPhoto = false
            }
        )
    }

    func removeBackground() {
        photoTask?.cancel()
        photoTask = nil
        state.isLoadingPhoto = false
        state.canvas.background = nil
    }

    func drawingToShare(canvasSize: CGSize, scale: CGFloat) -> DrawingShare {
        DrawingShare(canvas: state.canvas, size: canvasSize, scale: scale)
    }

    func prepareExport(canvasSize: CGSize, scale: CGFloat) {
        guard
            canvasSize.width > 0,
            canvasSize.height > 0,
            !state.isPreparingExport,
            state.export == nil
        else {
            return
        }
        let canvas = state.canvas
        state.isPreparingExport = true
        exportTask = Task.scoped(
            to: taskScope,
            operation: {
                guard let data = await CanvasRenderer.png(canvas, size: canvasSize, scale: scale) else {
                    throw CocoaError(.fileWriteUnknown)
                }
                return data
            },
            onSuccess: { [weak self] data in
                guard let self else { return }
                self.state.isPreparingExport = false
                self.state.export = DrawingExport(
                    document: DrawingPNG(data: data),
                    filename: "CreaXionz-\(Int(Date().timeIntervalSince1970 * 1_000))"
                )
            },
            onFailure: { [weak self] _ in
                self?.state.isPreparingExport = false
                self?.state.notice = .exportFailed
            }
        )
    }

    func finishExport(_ result: Result<URL, Error>) {
        state.export = nil
        switch result {
        case .success: state.notice = .drawingSaved
        case .failure: state.notice = .exportFailed
        }
    }

    func cancelExport() {
        state.export = nil
    }

    func dismissNotice() {
        state.notice = nil
    }

    private func updateHistoryControls() {
        state.canUndo = engine.canUndo
        state.canRedo = engine.canRedo
    }

    private func updateActiveStroke() {
        guard let stroke = engine.activeStroke else { return }
        let commands = stroke.commands
        guard commands.count != renderedCommandCount else { return }
        renderedCommandCount = commands.count
        state.canvas.activeStroke = Self.renderStroke(stroke, commands: commands)
    }

    private static func renderStroke(
        _ stroke: DrawingStroke,
        commands: [DrawingPathCommand]
    ) -> CanvasStroke {
        let path = CGMutablePath()
        var firstPoint: CGPoint?
        var extendsFromStart = false

        for command in commands {
            let point = CGPoint(x: CGFloat(command.x), y: CGFloat(command.y))
            switch command.kind {
            case .move:
                firstPoint = point
                path.move(to: point)
            case .quad:
                let control = CGPoint(x: CGFloat(command.controlX), y: CGFloat(command.controlY))
                path.addQuadCurve(to: point, control: control)
                extendsFromStart = true
            case .line:
                path.addLine(to: point)
                extendsFromStart = extendsFromStart || point != firstPoint
            default:
                break
            }
        }

        let argb = UInt32(bitPattern: stroke.colorArgb)
        let alpha = CGFloat(argb >> 24) / 255
        return CanvasStroke(
            path: path.copy() ?? path,
            dot: extendsFromStart ? nil : firstPoint,
            color: UIColor(rgb: argb, alpha: alpha).cgColor,
            width: CGFloat(stroke.width),
            isEraser: alpha == 0
        )
    }

    private nonisolated static func decodePhoto(_ data: Data) async -> UIImage? {
        await Task.detached(priority: .userInitiated) {
            let options = [
                kCGImageSourceCreateThumbnailFromImageAlways: true,
                kCGImageSourceCreateThumbnailWithTransform: true,
                kCGImageSourceThumbnailMaxPixelSize: 4096
            ] as CFDictionary
            guard
                let source = CGImageSourceCreateWithData(data as CFData, nil),
                let image = CGImageSourceCreateThumbnailAtIndex(source, 0, options)
            else {
                return nil
            }
            return UIImage(cgImage: image)
        }.value
    }
}
