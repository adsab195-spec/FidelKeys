import Foundation

/// Shared between the app and the keyboard through an App Group (falls back to standard defaults if the group is missing).
enum Prefs {
    static let defaults = UserDefaults(suiteName: "group.app.fidelkeys") ?? .standard
    static let keys: [(key: String, title: String, def: Bool)] = [
        ("phonetic", "Phonetic Latin → Amharic", false),
        ("predict", "Word prediction & suggestions", true),
        ("smartPunct", "Auto-space & smart punctuation", true),
        ("popups", "Key popups (character preview)", true),
        ("haptic", "Haptic feedback", true),
        ("sound", "Key sound", false),
        ("numberRow", "Number row", false),
    ]
    static func bool(_ k: String) -> Bool {
        if defaults.object(forKey: k) == nil { return keys.first { $0.key == k }?.def ?? false }
        return defaults.bool(forKey: k)
    }
    static func set(_ k: String, _ v: Bool) { defaults.set(v, forKey: k) }
}
