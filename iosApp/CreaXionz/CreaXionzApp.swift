import SwiftUI

@main
struct CreaXionzApp: App {
    @State private var welcomeViewModel = DrawingWelcomeViewModel()
    @State private var presentedWordmark = false

    var body: some Scene {
        WindowGroup {
            DrawingLaunchView(
                welcomeViewModel: welcomeViewModel,
                presentedWordmark: $presentedWordmark
            )
        }
    }
}

private struct DrawingLaunchView: View {
    @State private var editorViewModel = DrawingEditorViewModel()
    let welcomeViewModel: DrawingWelcomeViewModel
    @Binding var presentedWordmark: Bool

    var body: some View {
        if welcomeViewModel.showsWelcome {
            DrawingWelcomeView { option in
                presentedWordmark = true
                welcomeViewModel.startDrawing(with: option, in: editorViewModel)
            }
        } else {
            DrawingEditorView(viewModel: editorViewModel, presentedWordmark: $presentedWordmark)
        }
    }
}
