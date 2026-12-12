import SwiftUI
import UniformTypeIdentifiers

/// Captures the canvas when sharing starts and renders its PNG when the transfer requests it.
struct DrawingShare: Transferable {
    let canvas: DrawingCanvasState
    let size: CGSize
    let scale: CGFloat

    static var transferRepresentation: some TransferRepresentation {
        DataRepresentation(exportedContentType: .png) { drawing in
            guard let data = await CanvasRenderer.png(drawing.canvas, size: drawing.size, scale: drawing.scale) else {
                throw CocoaError(.fileWriteUnknown)
            }
            return data
        }
        .suggestedFileName("CreaXionz.png")
    }
}

struct DrawingExport {
    let document: DrawingPNG
    let filename: String
}

struct DrawingPNG: FileDocument {
    static let readableContentTypes: [UTType] = [.png]

    let data: Data

    init(data: Data) {
        self.data = data
    }

    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents else {
            throw CocoaError(.fileReadCorruptFile)
        }
        self.data = data
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}
