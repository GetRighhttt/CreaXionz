import SwiftUI

@main
struct CreaXionzApp: App {
    @State private var presentedWordmark = false

    var body: some Scene {
        WindowGroup {
            DrawingEditorView(presentedWordmark: $presentedWordmark)
        }
    }
}
