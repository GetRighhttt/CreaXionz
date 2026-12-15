//
//  AppleColorChecksApp.swift
//  CreaXionz Verification
//
//  Created by Stefan Bayne on 12/14/26.
//

import ImageIO
import SwiftUI
import UIKit

/// Runs production color, state, and export code with isolated preferences and a separate bundle ID.
@main
struct AppleColorChecksApp: App {
    var body: some Scene { WindowGroup { AppleColorChecksScreen() } }
}

struct AppleColorChecksScreen: View {
    @State private var report = "Running production color checks…"
    @State private var showsEditor = false
    @State private var presentedWordmark = true
    @State private var viewModel = DrawingEditorViewModel(
        colorsStore: SavedBrushColorsStore(defaults: UserDefaults(suiteName: "com.stefan.creaxionz.qa.editor")!)
    )

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    Button("Open drawing editor") { showsEditor = true }
                    Text(report).font(.system(.caption, design: .monospaced)).textSelection(.enabled)
                }.padding()
            }.navigationTitle("Apple Color Checks")
        }
        .fullScreenCover(isPresented: $showsEditor) {
            DrawingEditorView(viewModel: viewModel, presentedWordmark: $presentedWordmark)
        }
        .task {
            let output = URL.documentsDirectory
            do {
                report = try await AppleColorChecks.run(output: output)
            } catch {
                report = "FAILED: \(error)"
            }
            try? report.write(to: output.appendingPathComponent("report.txt"), atomically: true, encoding: .utf8)
        }
    }
}

@MainActor
enum AppleColorChecks {
    enum Failure: Error { case check(String) }

    static func require(_ condition: Bool, _ description: String) throws {
        if !condition { throw Failure.check(description) }
    }

    /// Exercises the production ViewModel, storage migration, P3 renderer and asynchronous export worker.
    static func run(output: URL) async throws -> String {
        var passed = ["Device: \(UIDevice.current.model), OS: \(UIDevice.current.systemVersion)"]
        let suite = "com.stefan.creaxionz.qa.regression"
        let defaults = UserDefaults(suiteName: suite)!
        defaults.removePersistentDomain(forName: suite)
        let store = SavedBrushColorsStore(defaults: defaults)
        defaults.set([NSNumber(value: 0x2563EB)], forKey: "savedBrushColors")
        try require(store.load() == [DrawingColorValue(rgb: 0x2563EB)], "Legacy swatch migration")
        try require(defaults.array(forKey: "savedBrushColors") != nil, "Legacy record retained")
        let model = DrawingEditorViewModel(colorsStore: store)
        model.configureDocumentIfNeeded(size: .zero, scale: 1)
        try require(model.state.document == nil, "Ignore invalid initial geometry")
        model.configureDocumentIfNeeded(size: CGSize(width: 64, height: 64), scale: 1)
        model.configureDocumentIfNeeded(size: CGSize(width: 128, height: 96), scale: 2)
        try require(model.state.document?.size == CGSize(width: 64, height: 64), "Resize preserves document bounds")
        try require(model.state.document?.exportScale == 1, "Display change preserves export resolution")
        try require(model.drawingToShare().size == CGSize(width: 64, height: 64), "Share uses fixed document")
        passed.append("PASS: fixed document geometry and export resolution across viewport changes")
        let green = UIColor(displayP3Red: 0, green: 1, blue: 0, alpha: 1)
        model.selectPickedColor(green.cgColor)
        let selected = model.state.selectedColor
        try require(selected.value.red < 0 && selected.value.green > 1, "Picker preserves extended values")
        model.saveColor(selected)
        let reloaded = DrawingEditorViewModel(colorsStore: store)
        try require(reloaded.state.savedColors.contains(selected), "Wide swatch survives reload")
        let invalid = DrawingColorValue(red: .nan, green: 0, blue: 0)
        try require(!store.save([invalid]), "Reject non-finite persistence")
        try require(store.load().contains(selected.value), "Failed save retains previous record")
        passed.append("PASS: legacy migration, wide swatch reload, invalid-save recovery")

        model.selectTool(.fill)
        model.beginStroke(at: CGPoint(x: 32, y: 32))
        var data = try await export(model)
        try assertPixel(data, expected: [0, 1, 0, 1], label: "Wide fill")
        try data.write(to: output.appendingPathComponent("wide-fill.png"))
        model.removeBackgroundFill()
        model.selectTool(.brush)
        stroke(model)
        data = try await export(model)
        try assertPixel(data, expected: [0, 1, 0, 1], label: "Wide brush")
        model.undo()
        try require(!model.state.canUndo && model.state.canRedo, "Undo state")
        model.redo()
        try assertPixel(await export(model), expected: [0, 1, 0, 1], label: "Redo retains color")
        try data.write(to: output.appendingPathComponent("wide-brush.png"))
        passed.append("PASS: picker → fill/brush → shared history → PNG; undo/redo")

        model.clear()
        model.selectTool(.fill)
        model.beginStroke(at: CGPoint(x: 32, y: 32))
        model.selectPickedColor(UIColor(displayP3Red: 1, green: 0, blue: 0, alpha: 1).cgColor)
        model.selectTool(.brush)
        model.setColorBlending(true)
        stroke(model)
        try assertPixel(await export(model), expected: [128.0 / 255, 127.0 / 255, 0, 1], label: "P3 blend")
        model.selectTool(.eraser)
        stroke(model)
        try assertPixel(await export(model), expected: [0, 1, 0, 1], label: "Eraser retains fill")
        model.undo()
        try assertPixel(await export(model), expected: [128.0 / 255, 127.0 / 255, 0, 1], label: "Undo eraser")
        passed.append("PASS: P3 blending, explicit eraser, undo eraser")

        model.clear()
        model.removeBackgroundFill()
        model.setColorBlending(false)
        model.selectPickedColor(green.cgColor)
        model.selectTool(.brush)
        model.beginStroke(at: CGPoint(x: 0, y: 12))
        model.moveStroke(through: [CGPoint(x: 32, y: 12)])
        model.endStroke(at: CGPoint(x: 64, y: 12))
        data = try await export(model)
        try assertPixel(data, expected: [0, 1, 0, 1], x: 32, y: 12, label: "Top-origin stroke")
        let bottom = try pixel(data, x: 32, y: 52)
        try require(bottom[0] > 0.8, "Stroke was not vertically flipped")
        let preview = try AppleDrawingRenderer.image(model.state.canvas, size: CGSize(width: 64, height: 64), scale: 1, bitsPerComponent: 8)
        let previewPixel = try pixel(preview, x: 32, y: 12)
        try require(zip(previewPixel, [CGFloat(0), 1, 0, 1]).allSatisfy { abs($0 - $1) < 0.01 }, "Preview P3 match")
        passed.append("PASS: top-left coordinates and 8-bit P3 preview match")

        let photo = try photoFixture()
        var photoCanvas = DrawingCanvasState()
        photoCanvas.background = UIImage(cgImage: photo)
        let photoData = try await AppleDrawingExportService.png(photoCanvas, size: CGSize(width: 64, height: 64), scale: 1)
        let sourceTop = try pixel(photo, x: 32, y: 12)
        let photoTop = try pixel(photoData, x: 32, y: 12)
        try require(zip(sourceTop, photoTop).allSatisfy { abs($0 - $1) < 0.002 }, "Photo orientation/profile")
        photoCanvas.background = UIImage(cgImage: photo, scale: 1, orientation: .down)
        let rotated = try await AppleDrawingExportService.png(photoCanvas, size: CGSize(width: 64, height: 64), scale: 1)
        let sourceBottom = try pixel(photo, x: 32, y: 52)
        let rotatedTop = try pixel(rotated, x: 32, y: 12)
        try require(zip(sourceBottom, rotatedTop).allSatisfy { abs($0 - $1) < 0.002 }, "Rotated photo orientation")
        try photoData.write(to: output.appendingPathComponent("photo.png"))
        passed.append("PASS: P3 photo background and orientation")

        let widePhoto = try photoFixture(width: 64, height: 32)
        var fittedCanvas = DrawingCanvasState()
        fittedCanvas.background = UIImage(cgImage: widePhoto)
        let fittedData = try await AppleDrawingExportService.png(fittedCanvas, size: CGSize(width: 64, height: 64), scale: 1)
        let firstHalf = try pixel(widePhoto, x: 32, y: 16)
        let fittedFirstHalf = try pixel(fittedData, x: 32, y: 24)
        let secondHalf = try pixel(widePhoto, x: 32, y: 48)
        let fittedSecondHalf = try pixel(fittedData, x: 32, y: 40)
        try require(zip(firstHalf, fittedFirstHalf).allSatisfy { abs($0 - $1) < 0.002 }, "Wide photo top remains visible")
        try require(zip(secondHalf, fittedSecondHalf).allSatisfy { abs($0 - $1) < 0.002 }, "Wide photo bottom remains visible")
        let margin = try pixel(fittedData, x: 32, y: 4)
        try require(margin[0] > 0.9 && margin[1] > 0.9 && margin[2] > 0.9, "Wide photo has paper margins")
        fittedCanvas.background = UIImage(cgImage: widePhoto, scale: 1, orientation: .right)
        let portraitData = try await AppleDrawingExportService.png(fittedCanvas, size: CGSize(width: 64, height: 64), scale: 1)
        let portraitMargin = try pixel(portraitData, x: 4, y: 32)
        try require(portraitMargin[0] > 0.9 && portraitMargin[1] > 0.9, "Rotated portrait photo fits without cropping")
        try fittedData.write(to: output.appendingPathComponent("whole-wide-photo.png"))
        try portraitData.write(to: output.appendingPathComponent("whole-portrait-photo.png"))
        passed.append("PASS: whole landscape and portrait photos fit with paper margins")

        model.configureDocumentIfNeeded(size: CGSize(width: 64, height: 64), scale: 1)
        model.prepareExport()
        let clock = ContinuousClock()
        let deadline = clock.now.advanced(by: .seconds(10))
        while model.state.isPreparingExport && clock.now < deadline { try await Task.sleep(for: .milliseconds(10)) }
        try require(model.state.export != nil && !model.state.isPreparingExport, "ViewModel export completion")
        model.finishExport(.success(output.appendingPathComponent("saved.png")))
        try require(model.state.export == nil && model.state.notice == .drawingSaved, "Export success state")
        model.dismissNotice()
        let failedModel = DrawingEditorViewModel(colorsStore: store)
        failedModel.configureDocumentIfNeeded(size: CGSize(width: 10000, height: 10000), scale: 1)
        failedModel.prepareExport()
        while failedModel.state.isPreparingExport && clock.now < deadline { try await Task.sleep(for: .milliseconds(10)) }
        try require(failedModel.state.notice == .exportFailed, "Invalid dimensions recover with notice")
        let canceled = Task { try await AppleDrawingExportService.png(model.state.canvas, size: CGSize(width: 64, height: 64), scale: 1) }
        canceled.cancel()
        do { _ = try await canceled.value; throw Failure.check("Cancellation returned data") }
        catch is CancellationError { }
        passed.append("PASS: export success/failure states and worker cancellation")
        passed += try await MicroscopeChecks.run(output: output)
        return passed.joined(separator: "\n")
    }

    static func stroke(_ model: DrawingEditorViewModel) {
        model.beginStroke(at: CGPoint(x: 0, y: 32))
        model.moveStroke(through: [CGPoint(x: 32, y: 32)])
        model.endStroke(at: CGPoint(x: 64, y: 32))
    }

    static func export(_ model: DrawingEditorViewModel) async throws -> Data {
        try await AppleDrawingExportService.png(model.state.canvas, size: CGSize(width: 64, height: 64), scale: 1)
    }

    static func assertPixel(_ data: Data, expected: [CGFloat], x: Int = 32, y: Int = 32, label: String) throws {
        let actual = try pixel(data, x: x, y: y)
        try require(zip(actual, expected).allSatisfy { abs($0 - $1) < 0.002 }, "\(label): \(actual)")
    }

    static func pixel(_ data: Data, x: Int, y: Int) throws -> [CGFloat] {
        guard let source = CGImageSourceCreateWithData(data as CFData, nil),
              let image = CGImageSourceCreateImageAtIndex(source, 0, nil) else { throw Failure.check("PNG decode") }
        try require(image.colorSpace?.name == CGColorSpace.displayP3, "PNG P3 profile")
        try require(image.bitsPerComponent == 16, "PNG 16-bit precision")
        return try pixel(image, x: x, y: y)
    }

    static func pixel(_ image: CGImage, x: Int, y: Int) throws -> [CGFloat] {
        guard let context = CGContext(data: nil, width: 64, height: 64, bitsPerComponent: 32, bytesPerRow: 0,
            space: AppleColorService.outputSpace, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
                | CGBitmapInfo.floatComponents.rawValue | CGBitmapInfo.byteOrder32Little.rawValue),
              let data = context.data else { throw Failure.check("Sampling context") }
        context.draw(image, in: CGRect(x: 0, y: 0, width: 64, height: 64))
        let row = data.advanced(by: y * context.bytesPerRow).assumingMemoryBound(to: Float.self)
        return (0..<4).map { CGFloat(row[x * 4 + $0]) }
    }

    static func photoFixture(width: Int = 64, height: Int = 64) throws -> CGImage {
        guard let context = CGContext(data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
            space: AppleColorService.outputSpace, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue) else {
            throw Failure.check("Photo fixture")
        }
        context.setFillColor(UIColor(displayP3Red: 0, green: 1, blue: 0, alpha: 1).cgColor)
        context.fill(CGRect(x: 0, y: 0, width: width, height: height / 2))
        context.setFillColor(UIColor(displayP3Red: 1, green: 0, blue: 0, alpha: 1).cgColor)
        context.fill(CGRect(x: 0, y: height / 2, width: width, height: height / 2))
        guard let image = context.makeImage() else { throw Failure.check("Photo fixture image") }
        return image
    }
}
