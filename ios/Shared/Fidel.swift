import Foundation

/// Ethiopic helpers (port of core/Fidel.kt): 8 forms per base, homophone folding and vowel-order-free "skeleton" keys.
enum Fidel {
    static func ch(_ v: UInt32) -> Character { Character(UnicodeScalar(v) ?? "?") }
    static func defined(_ v: UInt32) -> Bool {
        guard let u = UnicodeScalar(v) else { return false }
        return u.properties.generalCategory != .unassigned && v != 0x12BF
    }
    static let labial: [UInt32: UInt32] = [0x1240: 0x124B, 0x12A8: 0x12B3, 0x1308: 0x1313, 0x1280: 0x128B]

    static func base(of v: UInt32) -> UInt32? {
        guard v >= 0x1200 && v <= 0x1357 else { return nil }
        return v - (v - 0x1200) % 8
    }

    /// The (up to) 8 forms of a base consonant.
    static func forms(_ base: UInt32) -> [Character] {
        (0..<8).compactMap { i -> Character? in
            let v: UInt32 = (i == 7 ? labial[base] : nil) ?? base + UInt32(i)
            return defined(v) ? ch(v) : nil
        }
    }

    private static let foldMap: [UInt32: UInt32] = [
        0x1210: 0x1200, 0x1280: 0x1200, 0x12B8: 0x1200, // ሐ ኀ ኸ -> ሀ
        0x1220: 0x1230,                                   // ሠ -> ሰ
        0x12D0: 0x12A0,                                   // ዐ -> አ
        0x1340: 0x1338,                                   // ፀ -> ጸ
    ]

    /// Same letters, any vowel order and any homophone spelling: ሰላም ~ ሱሳም.
    static func skeleton(_ s: String) -> String {
        String(s.unicodeScalars.map { u -> Character in
            if let b = base(of: u.value) { return ch(foldMap[b] ?? b) }
            return Character(u)
        })
    }
}
