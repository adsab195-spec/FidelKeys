import UIKit

/// FidelKeys keyboard extension: Amharic grid (tap a letter, pick its vowel order from the strip), English with optional phonetic
/// Latin -> Amharic conversion, quick settings panel, suggestions. Logic comes from Shared/ (Fidel, Phonetic, WordDictionary).
final class KeyboardViewController: UIInputViewController, UIInputViewAudioFeedback {
    var enableInputClicksWhenVisible: Bool { true }

    private enum Mode { case amharic, english, symbols }
    private var mode: Mode = .amharic
    private var shift = false
    private var pending: UInt32?                       // base letter just typed -> vowel-order strip is shown
    private var lastConversion: (raw: String, fixed: String)?
    private var lastSpace = Date.distantPast

    private let root = UIStackView()
    private let bar = UIStackView()                    // suggestions / order strip
    private let grid = UIStackView()
    private var quickPanel: UIView?
    private var preview: UILabel?
    private var heightC: NSLayoutConstraint?

    private let amRows: [[String]] = [
        Array("ሀለሐመሠረሰሸቀበቨ").map(String.init), Array("ተቸየነኘአከኸወዘዠ").map(String.init), Array("ደጀገጠጨጰጸፈፐ").map(String.init),
    ]
    private let enRows = ["qwertyuiop", "asdfghjkl", "zxcvbnm"].map { Array($0).map(String.init) }
    private let symRows: [[String]] = [Array("1234567890").map(String.init), Array("-/:;()$&@\"").map(String.init), Array(".,?!'#%*+=").map(String.init)]

    // MARK: setup
    override func viewDidLoad() {
        super.viewDidLoad()
        root.axis = .vertical; root.spacing = 6; root.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(root)
        NSLayoutConstraint.activate([
            root.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 3), root.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -3),
            root.topAnchor.constraint(equalTo: view.topAnchor, constant: 4), root.bottomAnchor.constraint(equalTo: view.bottomAnchor, constant: -4),
        ])
        bar.axis = .horizontal; bar.distribution = .fillEqually; bar.spacing = 4
        grid.axis = .vertical; grid.distribution = .fillEqually; grid.spacing = 6
        root.addArrangedSubview(bar); root.addArrangedSubview(grid)
        bar.heightAnchor.constraint(equalToConstant: 38).isActive = true
        let h = view.heightAnchor.constraint(equalToConstant: 270); h.priority = .defaultHigh; h.isActive = true; heightC = h
    }

    override func viewWillAppear(_ animated: Bool) { super.viewWillAppear(animated); rebuild() }
    override func textDidChange(_ textInput: UITextInput?) { refreshBar() }

    // MARK: building
    private func rebuild() {
        quickPanel?.removeFromSuperview(); quickPanel = nil
        grid.arrangedSubviews.forEach { $0.removeFromSuperview() }
        let numRow = Prefs.bool("numberRow") && mode != .symbols
        heightC?.constant = numRow ? 310 : 270
        if numRow { grid.addArrangedSubview(makeRow(Array("1234567890").map { ($0.description, 1, .letter) })) }
        switch mode {
        case .amharic:
            for r in amRows { grid.addArrangedSubview(makeRow(r.map { ($0, 1, .letter) })) }
            grid.addArrangedSubview(bottomRow(extra: ["ፀ", "ዐ", "ኀ"], left: "EN"))
        case .english:
            grid.addArrangedSubview(makeRow(enRows[0].map { (shift ? $0.uppercased() : $0, 1, .letter) }))
            grid.addArrangedSubview(makeRow(enRows[1].map { (shift ? $0.uppercased() : $0, 1, .letter) }, inset: 0.5))
            grid.addArrangedSubview(makeRow([("⇧", 1.5, .special)] + enRows[2].map { (shift ? $0.uppercased() : $0, 1, .letter) } + [("⌫", 1.5, .special)]))
            grid.addArrangedSubview(bottomRow(extra: [",", "."], left: "አማ"))
        case .symbols:
            for r in symRows { grid.addArrangedSubview(makeRow(r.map { ($0, 1, .letter) })) }
            grid.addArrangedSubview(bottomRow(extra: [], left: "ABC"))
        }
        refreshBar()
    }

    private enum Kind { case letter, special }

    private func color(_ kind: Kind) -> UIColor {
        UIColor { t in
            let dark = t.userInterfaceStyle == .dark
            switch kind {
            case .letter: return dark ? UIColor(white: 0.36, alpha: 1) : .white
            case .special: return dark ? UIColor(white: 0.24, alpha: 1) : UIColor(white: 0.68, alpha: 1)
            }
        }
    }

    private func key(_ title: String, _ kind: Kind) -> UIButton {
        let b = UIButton(type: .custom)
        b.setTitle(title, for: .normal); b.setTitleColor(.label, for: .normal)
        b.titleLabel?.font = .systemFont(ofSize: title.count > 2 ? 15 : 22)
        b.backgroundColor = color(kind); b.layer.cornerRadius = 7
        b.layer.shadowColor = UIColor.black.cgColor; b.layer.shadowOpacity = 0.25; b.layer.shadowRadius = 0; b.layer.shadowOffset = CGSize(width: 0, height: 1)
        b.addAction(UIAction { [weak self, weak b] _ in self?.hidePreview(); self?.tap(title, b) }, for: .touchUpInside)
        b.addAction(UIAction { [weak self, weak b] _ in if kind == .letter, let b { self?.showPreview(title, over: b) } }, for: .touchDown)
        b.addAction(UIAction { [weak self] _ in self?.hidePreview() }, for: [.touchUpOutside, .touchCancel, .touchDragExit])
        return b
    }

    private func makeRow(_ items: [(String, CGFloat, Kind)], inset: CGFloat = 0) -> UIStackView {
        let row = UIStackView(); row.axis = .horizontal; row.spacing = 4; row.distribution = .fill
        if inset > 0 { row.addArrangedSubview(spacer()) ; (row.arrangedSubviews[0].widthAnchor.constraint(equalToConstant: 0)).isActive = false }
        var unit: UIButton?
        var leadSpacer: UIView?
        if inset > 0 { leadSpacer = row.arrangedSubviews.first }
        for (t, w, k) in items {
            let b = key(t, k); row.addArrangedSubview(b)
            if let u = unit { b.widthAnchor.constraint(equalTo: u.widthAnchor, multiplier: w).isActive = true } else { unit = b; if w != 1 { } }
        }
        if let l = leadSpacer, let u = unit { l.widthAnchor.constraint(equalTo: u.widthAnchor, multiplier: inset).isActive = true; row.addArrangedSubview(spacer(width: u, mult: inset)) }
        return row
    }

    private func spacer(width: UIView? = nil, mult: CGFloat = 1) -> UIView {
        let v = UIView()
        if let w = width { v.widthAnchor.constraint(equalTo: w.widthAnchor, multiplier: mult).isActive = true }
        return v
    }

    private func bottomRow(extra: [String], left: String) -> UIStackView {
        var items: [(String, CGFloat, Kind)] = [(mode == .symbols ? "ABC" : "?12", 1.3, .special), (left, 1.1, .special)]
        if needsInputModeSwitchKey { items.append(("🌐", 1, .special)) }
        let spaceTitle = mode == .amharic ? "አማርኛ" : mode == .english ? "English" : "space"
        items += extra.prefix(extra.count > 2 ? 1 : extra.count).map { ($0, 1, .letter) }
        items.append((spaceTitle, 4, .letter))
        items += extra.dropFirst(extra.count > 2 ? 1 : extra.count).map { ($0, 1, .letter) }
        items += [("⚙︎", 1, .special), ("↵", 1.4, .special)]
        return makeRow(items)
    }

    // MARK: key handling
    private var proxy: UITextDocumentProxy { textDocumentProxy }
    private func feedback() {
        if Prefs.bool("haptic"), hasFullAccess { UIImpactFeedbackGenerator(style: .light).impactOccurred() }
        if Prefs.bool("sound") { UIDevice.current.playInputClick() }
    }

    private func tap(_ t: String, _ b: UIButton?) {
        feedback()
        switch t {
        case "⌫": backspace()
        case "↵": finishWord(); pending = nil; proxy.insertText("\n"); lastConversion = nil
        case "⇧": shift.toggle(); rebuild()
        case "?12": mode = .symbols; rebuild()
        case "ABC": mode = .english; rebuild()
        case "EN": mode = .english; pending = nil; rebuild()
        case "አማ": mode = .amharic; rebuild()
        case "🌐": advanceToNextInputMode()
        case "⚙︎": toggleQuick()
        case "አማርኛ", "English", "space": space()
        default: typeKey(t)
        }
        if shift && mode == .english && t != "⇧" && t.count == 1 && t.first!.isLetter { shift = false; rebuild() }
        refreshBar()
    }

    private func typeKey(_ t: String) {
        if mode == .amharic, let u = t.unicodeScalars.first, let base = Fidel.base(of: u.value), t.count == 1 {
            // base letters from the grid: insert first order, show vowel strip
            let first = Fidel.forms(base).first.map(String.init) ?? t
            proxy.insertText(first); pending = base; lastConversion = nil; return
        }
        pending = nil
        if mode == .english, isPunct(t) { finishWord(sep: t); tidySpaceBefore(t) }
        proxy.insertText(t); lastConversion = nil
    }

    private func isPunct(_ t: String) -> Bool { t.count == 1 && ".,;:!?".contains(t) }

    private func tidySpaceBefore(_ t: String) {
        guard Prefs.bool("smartPunct"), let before = proxy.documentContextBeforeInput, before.hasSuffix(" "), before.count >= 2,
              before[before.index(before.endIndex, offsetBy: -2)].isLetter || before[before.index(before.endIndex, offsetBy: -2)].isNumber else { return }
        proxy.deleteBackward()
    }

    private func space() {
        pending = nil
        let now = Date()
        if Prefs.bool("smartPunct"), now.timeIntervalSince(lastSpace) < 0.5, let b = proxy.documentContextBeforeInput, b.hasSuffix(" "), b.count >= 2,
           b[b.index(b.endIndex, offsetBy: -2)].isLetter {
            proxy.deleteBackward(); proxy.insertText(mode == .amharic ? "። " : ". "); lastSpace = .distantPast; return
        }
        finishWord(sep: " "); proxy.insertText(" "); lastSpace = now
    }

    /// On a separator, convert the Latin word to Amharic when phonetic mode is on. Backspace right after restores the Latin text.
    private func finishWord(sep: String = "\n") {
        guard mode == .english, Prefs.bool("phonetic"), let w = currentWord(), Phonetic.isLatinWord(w),
              let fix = Phonetic.candidates(w, limit: 1).first else { return }
        for _ in 0..<w.count { proxy.deleteBackward() }
        proxy.insertText(fix)
        lastConversion = (w, fix + sep)
    }

    private func backspace() {
        if let c = lastConversion, let before = proxy.documentContextBeforeInput, before.hasSuffix(c.fixed) {
            for _ in 0..<c.fixed.count { proxy.deleteBackward() }
            proxy.insertText(c.raw); lastConversion = nil; return
        }
        lastConversion = nil; pending = nil
        proxy.deleteBackward()
    }

    // MARK: suggestions / vowel strip
    private func currentWord() -> String? {
        guard let b = proxy.documentContextBeforeInput else { return nil }
        let w = String(b.reversed().prefix { $0.isLetter || $0 == "'" }.reversed())
        return w.isEmpty ? nil : w
    }

    private func refreshBar() {
        bar.arrangedSubviews.forEach { $0.removeFromSuperview() }
        if let base = pending, mode == .amharic {
            for f in Fidel.forms(base) { bar.addArrangedSubview(chip(String(f)) { [weak self] in self?.pickOrder(f) }) }
            return
        }
        guard Prefs.bool("predict"), let w = currentWord() else { return }
        var list: [String] = []
        if mode == .english && Prefs.bool("phonetic") && Phonetic.isLatinWord(w) { list = [w] + Phonetic.candidates(w, limit: 3) }
        else if w.unicodeScalars.contains(where: { $0.value >= 0x1200 && $0.value <= 0x137F }) { list = WordDictionary.amharic.suggest(w, limit: 3) }
        else if mode == .english { list = WordDictionary.english.suggest(w.lowercased(), limit: 3) }
        for s in list.prefix(3) { bar.addArrangedSubview(chip(s) { [weak self] in self?.pickSuggestion(s, replacing: w) }) }
    }

    private func chip(_ t: String, _ action: @escaping () -> Void) -> UIButton {
        let b = UIButton(type: .custom)
        b.setTitle(t, for: .normal); b.setTitleColor(.label, for: .normal); b.titleLabel?.font = .systemFont(ofSize: 20)
        b.backgroundColor = color(.letter).withAlphaComponent(0.6); b.layer.cornerRadius = 7
        b.addAction(UIAction { _ in action() }, for: .touchUpInside)
        return b
    }

    private func pickOrder(_ f: Character) { feedback(); proxy.deleteBackward(); proxy.insertText(String(f)) }

    private func pickSuggestion(_ s: String, replacing w: String) {
        feedback()
        for _ in 0..<w.count { proxy.deleteBackward() }
        proxy.insertText(Prefs.bool("smartPunct") ? s + " " : s); pending = nil; lastConversion = nil; refreshBar()
    }

    // MARK: popups + quick settings
    private func showPreview(_ t: String, over b: UIButton) {
        guard Prefs.bool("popups") else { return }
        hidePreview()
        let l = UILabel(); l.text = t; l.font = .systemFont(ofSize: 32); l.textAlignment = .center
        l.backgroundColor = color(.letter); l.layer.cornerRadius = 8; l.clipsToBounds = true
        let f = b.convert(b.bounds, to: view)
        l.frame = CGRect(x: f.midX - 28, y: max(0, f.minY - 58), width: 56, height: 54)
        view.addSubview(l); preview = l
    }
    private func hidePreview() { preview?.removeFromSuperview(); preview = nil }

    private func toggleQuick() {
        if let q = quickPanel { q.removeFromSuperview(); quickPanel = nil; return }
        let panel = UIView(); panel.backgroundColor = UIColor { $0.userInterfaceStyle == .dark ? UIColor(white: 0.12, alpha: 1) : UIColor(white: 0.85, alpha: 1) }
        panel.translatesAutoresizingMaskIntoConstraints = false
        let title = UILabel(); title.text = "Quick settings"; title.font = .boldSystemFont(ofSize: 16)
        let done = UIButton(type: .system); done.setTitle("Done", for: .normal)
        done.addAction(UIAction { [weak self] _ in self?.toggleQuick(); self?.rebuild() }, for: .touchUpInside)
        let head = UIStackView(arrangedSubviews: [title, done]); head.distribution = .equalSpacing
        let col = UIStackView(arrangedSubviews: [head]); col.axis = .vertical; col.spacing = 4; col.translatesAutoresizingMaskIntoConstraints = false
        for item in Prefs.keys {
            let sw = UISwitch(); sw.isOn = Prefs.bool(item.key)
            sw.addAction(UIAction { _ in Prefs.set(item.key, sw.isOn) }, for: .valueChanged)
            let l = UILabel(); l.text = item.title; l.font = .systemFont(ofSize: 14)
            let r = UIStackView(arrangedSubviews: [l, sw]); r.distribution = .equalSpacing; col.addArrangedSubview(r)
        }
        let more = UILabel(); more.text = "More options: open the FidelKeys app."; more.font = .systemFont(ofSize: 12); more.textColor = .secondaryLabel
        col.addArrangedSubview(more)
        panel.addSubview(col); view.addSubview(panel)
        NSLayoutConstraint.activate([
            panel.leadingAnchor.constraint(equalTo: view.leadingAnchor), panel.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            panel.topAnchor.constraint(equalTo: view.topAnchor), panel.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            col.leadingAnchor.constraint(equalTo: panel.leadingAnchor, constant: 12), col.trailingAnchor.constraint(equalTo: panel.trailingAnchor, constant: -12),
            col.topAnchor.constraint(equalTo: panel.topAnchor, constant: 6),
        ])
        quickPanel = panel
    }
}
