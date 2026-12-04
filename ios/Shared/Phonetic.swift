import Foundation

/// Latin -> Amharic (port of core/Phonetic.kt). Rules (case matters):
///  hA hu hi ha he h ho = ሀ ሁ ሂ ሃ ሄ ህ ሆ; first order is "hA" for the ሀ family and capital E elsewhere (kE = ከ);
///  consonant + "ua" = labialized (kua = ኳ); ch = ቸ, Ch = ጨ, x = ሸ; double the letter for the strong twin: tt pp kk zz cc ss = ጠ ጰ ኸ ዠ ጨ ጸ;
///  t' p' k' z' and capital T P K Z inside a word also work. A capital first letter is only auto-capitalization.
enum Phonetic {
    private static let C: [String: UInt32] = [
        "h": 0x1200, "l": 0x1208, "m": 0x1218, "r": 0x1228, "s": 0x1230, "sh": 0x1238, "q": 0x1240, "b": 0x1260, "v": 0x1268,
        "t": 0x1270, "ch": 0x1278, "n": 0x1290, "ny": 0x1298, "gn": 0x1298, "k": 0x12A8, "kh": 0x12B8, "w": 0x12C8, "z": 0x12D8,
        "zh": 0x12E0, "y": 0x12E8, "d": 0x12F0, "j": 0x1300, "g": 0x1308, "f": 0x1348, "p": 0x1350, "ts": 0x1338, "x": 0x1238, "c": 0x1278,
    ]
    private static let glottal: UInt32 = 0x12A0
    private static let DOUBLE: [Character: UInt32] = ["t": 0x1320, "p": 0x1330, "k": 0x12B8, "z": 0x12E0, "c": 0x1328, "s": 0x1338]
    private static let APOS: [String: UInt32] = ["t": 0x1320, "p": 0x1330, "k": 0x12B8, "z": 0x12E0, "ch": 0x1328, "s": 0x1338, "h": 0x1210]
    private static let ALTS: [UInt32: [UInt32]] = [
        0x1200: [0x1210, 0x1280], 0x1230: [0x1220, 0x1338], 0x12A0: [0x12D0],
        0x12A8: [0x12B8], 0x12D8: [0x12E0], 0x12B8: [0x12A8], 0x12E0: [0x12D8],
        0x1270: [0x1320], 0x1278: [0x1328], 0x1350: [0x1330],
        0x1320: [0x1270], 0x1328: [0x1278], 0x1330: [0x1350], 0x1338: [0x1230, 0x1340],
    ]

    private struct Tok { var base: UInt32; var order: Int }
    private static func isVowel(_ c: Character) -> Bool { "aeiou".contains(c.lowercased()) }

    private static func vowel(_ s: [Character], _ i: Int, initial: Bool, eAsFirst: Bool, prevH: Bool) -> (Int, Int) {
        let c = s[i], lc = Character(c.lowercased())
        let dbl = i + 1 < s.count && Character(s[i + 1].lowercased()) == lc
        if !initial && c == "E" { return (0, 1) }
        if !initial && c == "A" && prevH { return (0, 1) }
        if lc == "u" && i + 1 < s.count && s[i + 1] == "a" { return (7, 2) }
        switch lc {
        case "a": return dbl ? (3, 2) : (initial ? (0, 1) : (3, 1))
        case "e": return dbl ? (2, 2) : (initial ? (5, 1) : (eAsFirst ? (0, 1) : (4, 1)))
        case "i": return (2, 1)
        case "o": return dbl ? (1, 2) : (6, 1)
        default: return (1, 1)
        }
    }

    private static func tokenize(_ latin: String, eAsFirst: Bool = false, doubling: Bool = true) -> [Tok] {
        let s = Array(latin.filter { $0.isASCII && ($0.isLetter || $0 == "'") })
        var out: [Tok] = []
        var i = 0
        while i < s.count {
            let c = s[i]
            if c == "'" { i += 1; continue }
            if isVowel(c) {
                let (o, n) = vowel(s, i, initial: out.isEmpty, eAsFirst: eAsFirst, prevH: false)
                out.append(Tok(base: glottal, order: o)); i += n; continue
            }
            let lc = Character(c.lowercased())
            let two = i + 1 < s.count ? String(lc) + s[i + 1].lowercased() : ""
            let key = C[two] != nil ? two : String(lc)
            guard var base = C[key] else { i += 1; continue }
            if c.isUppercase {
                if key == "ch" { base = 0x1328 }
                else if i > 0 { switch key { case "t": base = 0x1320; case "s": base = 0x1338; case "p": base = 0x1330; case "k": base = 0x12B8; case "z": base = 0x12E0; default: break } }
            }
            i += key.count
            if doubling, key.count == 1, let d = DOUBLE[lc], i < s.count, Character(s[i].lowercased()) == lc { base = d; i += 1 }
            if i < s.count, s[i] == "'" { base = APOS[key] ?? base; i += 1 }
            if i < s.count, isVowel(s[i]) {
                let (o, n) = vowel(s, i, initial: false, eAsFirst: eAsFirst, prevH: key == "h")
                out.append(Tok(base: base, order: o)); i += n
            } else { out.append(Tok(base: base, order: 5)) }
        }
        return out
    }

    private static func render(_ t: [Tok], swapAt: Int = -1, swapTo: UInt32 = 0) -> String {
        var r = ""
        for (i, k) in t.enumerated() {
            let base = i == swapAt ? swapTo : k.base
            if k.order == 7 { let f = Fidel.forms(base); r.append(f.count > 7 ? f[7] : Fidel.ch(base + 3)) }
            else { r.append(Fidel.ch(base + UInt32(k.order))) }
        }
        return r
    }

    static func transliterate(_ latin: String) -> String { render(tokenize(latin)) }

    static func isLatinWord(_ w: String) -> Bool {
        w.contains { $0.isASCII && $0.isLetter } && w.allSatisfy { $0.isASCII && ($0.isLetter || $0 == "'") }
    }

    /// Ranked Amharic candidates; dictionary hits first, the plain transliteration as a last resort.
    static func candidates(_ word: String, limit: Int = 5, dict: WordDictionary = .amharic) -> [String] {
        let t = tokenize(word)
        if t.isEmpty { return [] }
        let primary = render(t), loose = render(tokenize(word, eAsFirst: true))
        let plain = render(tokenize(word, doubling: false)), plainLoose = render(tokenize(word, eAsFirst: true, doubling: false))
        var variants: [String] = []
        for v in [primary, loose, plain, plainLoose] where !variants.contains(v) { variants.append(v) }
        for i in t.indices { for a in ALTS[t[i].base] ?? [] { let v = render(t, swapAt: i, swapTo: a); if !variants.contains(v) { variants.append(v) } } }
        var out: [String] = []
        for v in variants {
            for w in dict.suggest(v, limit: limit) where !out.contains(w) { out.append(w) }
            if out.count >= limit { break }
        }
        if let exact = [primary, loose, plain, plainLoose].first(where: { dict.isKnown($0) }) { out.removeAll { $0 == exact }; out.insert(exact, at: 0) }
        else if out.isEmpty { out.append(primary) }
        return Array(out.prefix(limit))
    }
}
