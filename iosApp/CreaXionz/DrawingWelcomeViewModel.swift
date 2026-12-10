import Foundation
import Observation

/// Tracks whether to show the welcome and prepares the selected canvas.
@MainActor
@Observable
final class DrawingWelcomeViewModel {
    enum StartOption {
        case blankCanvas
        case samplePhoto
    }

    private(set) var showsWelcome: Bool

    private let defaults: UserDefaults
    private static let completionKey = "hasCompletedWelcome"

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        showsWelcome = !defaults.bool(forKey: Self.completionKey)
    }

    func startDrawing(with option: StartOption, in editor: DrawingEditorViewModel) {
        guard showsWelcome else { return }

        if option == .samplePhoto {
            editor.loadSampleBackground()
        }

        defaults.set(true, forKey: Self.completionKey)
        showsWelcome = false
    }
}
