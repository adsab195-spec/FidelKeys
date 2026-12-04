import Foundation

/// Word list with frequencies ("word count" per line). Lookup = prefix match, then skeleton-prefix match (ignores vowel order and homophones).
final class WordDictionary {
    static let amharic = WordDictionary(resource: "am_words")
    static let english = WordDictionary(resource: "en_words")

    private var words: [(w: String, f: Int)] = []
    private var bySkeleton: [(k: String, i: Int)] = []
    private var exact: [String: Int] = [:]

    init(resource: String) {
        guard let url = Bundle.main.url(forResource: resource, withExtension: "txt"),
              let text = try? String(contentsOf: url, encoding: .utf8) else { return }
        for line in text.split(separator: "\n") {
            let p = line.split(separator: " ")
            guard let w = p.first else { continue }
            let f = p.count > 1 ? Int(p[1]) ?? 1 : 1
            exact[String(w)] = words.count
            words.append((String(w), f))
        }
        bySkeleton = words.enumerated().map { (Fidel.skeleton($0.element.w), $0.offset) }.sorted { $0.k < $1.k }
    }

    func isKnown(_ w: String) -> Bool { exact[w] != nil }

    func suggest(_ prefix: String, limit: Int = 6) -> [String] {
        guard !prefix.isEmpty, !words.isEmpty else { return [] }
        let key = Fidel.skeleton(prefix)
        var lo = 0, hi = bySkeleton.count
        while lo < hi { let m = (lo + hi) / 2; if bySkeleton[m].k < key { lo = m + 1 } else { hi = m } }
        var found: [(w: String, f: Int, exactPrefix: Bool)] = []
        var i = lo
        while i < bySkeleton.count, bySkeleton[i].k.hasPrefix(key), found.count < 400 {
            let e = words[bySkeleton[i].i]
            found.append((e.w, e.f, e.w.hasPrefix(prefix)))
            i += 1
        }
        found.sort { ($0.exactPrefix ? 1 : 0, $0.f) > ($1.exactPrefix ? 1 : 0, $1.f) }
        return found.prefix(limit).map { $0.w }
    }
}
