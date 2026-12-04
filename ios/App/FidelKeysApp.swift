import SwiftUI

@main
struct FidelKeysApp: App {
    var body: some Scene { WindowGroup { ContentView() } }
}

struct ContentView: View {
    @State private var values: [String: Bool] = Dictionary(uniqueKeysWithValues: Prefs.keys.map { ($0.key, Prefs.bool($0.key)) })
    @State private var test = ""

    var body: some View {
        NavigationView {
            Form {
                Section("Set up") {
                    Text("1. Settings → General → Keyboard → Keyboards → Add New Keyboard → FidelKeys")
                    Text("2. Tap the 🌐 key while typing to switch to FidelKeys. Full Access is optional (only needed for haptics).")
                }
                Section("Typing options") {
                    ForEach(Prefs.keys, id: \.key) { item in
                        Toggle(item.title, isOn: Binding(get: { values[item.key] ?? item.def },
                                                         set: { values[item.key] = $0; Prefs.set(item.key, $0) }))
                    }
                }
                Section("Phonetic rules") {
                    Text("hA hu hi ha he h ho = ሀ ሁ ሂ ሃ ሄ ህ ሆ\nkE = ከ · kua mua sua rua xua chua Chua = ኳ ሟ ሷ ሯ ሿ ቿ ጯ\nDouble the letter: tt pp kk zz cc ss = ጠ ጰ ኸ ዠ ጨ ጸ")
                        .font(.footnote)
                }
                Section("Try it") { TextField("Type here with FidelKeys", text: $test) }
            }
            .navigationTitle("FidelKeys")
        }
    }
}
