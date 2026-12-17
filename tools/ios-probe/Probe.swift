import UIKit
import SwiftUI
import ObjectiveC

let args = CommandLine.arguments
func arg(_ k: String, _ d: String) -> String { if let i = args.firstIndex(of: k), i + 1 < args.count { return args[i + 1] }; return d }
let mode = arg("-mode", "dump-colors")
let outDir = arg("-out", NSTemporaryDirectory())
let sceneFile = arg("-scene", "")

func writeJSON(_ obj: Any, _ name: String) {
    try? FileManager.default.createDirectory(atPath: outDir, withIntermediateDirectories: true)
    let d = try! JSONSerialization.data(withJSONObject: obj, options: [.prettyPrinted, .sortedKeys])
    try! d.write(to: URL(fileURLWithPath: outDir + "/" + name))
}
func r(_ v: CGFloat) -> Double { let x = (Double(v) * 1000).rounded() / 1000; return x.isFinite && abs(x) < 1e9 ? x : -1 }

// MARK: colors
let colorNames: [(String, UIColor)] = [
    ("systemRed", .systemRed), ("systemOrange", .systemOrange), ("systemYellow", .systemYellow), ("systemGreen", .systemGreen),
    ("systemMint", .systemMint), ("systemTeal", .systemTeal), ("systemCyan", .systemCyan), ("systemBlue", .systemBlue),
    ("systemIndigo", .systemIndigo), ("systemPurple", .systemPurple), ("systemPink", .systemPink), ("systemBrown", .systemBrown),
    ("systemGray", .systemGray), ("systemGray2", .systemGray2), ("systemGray3", .systemGray3), ("systemGray4", .systemGray4),
    ("systemGray5", .systemGray5), ("systemGray6", .systemGray6),
    ("label", .label), ("secondaryLabel", .secondaryLabel), ("tertiaryLabel", .tertiaryLabel), ("quaternaryLabel", .quaternaryLabel),
    ("placeholderText", .placeholderText), ("link", .link), ("separator", .separator), ("opaqueSeparator", .opaqueSeparator),
    ("systemFill", .systemFill), ("secondarySystemFill", .secondarySystemFill), ("tertiarySystemFill", .tertiarySystemFill),
    ("quaternarySystemFill", .quaternarySystemFill),
    ("systemBackground", .systemBackground), ("secondarySystemBackground", .secondarySystemBackground),
    ("tertiarySystemBackground", .tertiarySystemBackground),
    ("systemGroupedBackground", .systemGroupedBackground), ("secondarySystemGroupedBackground", .secondarySystemGroupedBackground),
    ("tertiarySystemGroupedBackground", .tertiarySystemGroupedBackground),
    ("lightText", .lightText), ("darkText", .darkText), ("tintColor", UIView().tintColor),
]

func rgba(_ c: UIColor, _ t: UITraitCollection) -> [Double] {
    let cg = c.resolvedColor(with: t).cgColor
    let sp = CGColorSpace(name: CGColorSpace.extendedSRGB)!
    let x = cg.converted(to: sp, intent: .defaultIntent, options: nil) ?? cg
    let k = x.components ?? [0, 0, 0, 1]
    return k.count >= 4 ? k.map { Double(($0 * 100000).rounded() / 100000) } : [k[0], k[0], k[0], k.last ?? 1]
}

func dumpColors() {
    var out: [String: Any] = ["os": UIDevice.current.systemVersion, "colorSpace": "extendedSRGB", "format": "[r,g,b,a]"]
    var combos: [String: [String: [Double]]] = [:]
    for style in [UIUserInterfaceStyle.light, .dark] {
        for hc in [UIAccessibilityContrast.normal, .high] {
            for lvl in [UIUserInterfaceLevel.base, .elevated] {
                let key = "\(style == .light ? "light" : "dark")_\(hc == .normal ? "normal" : "high")_\(lvl == .base ? "base" : "elevated")"
                let t = UITraitCollection(traitsFrom: [UITraitCollection(userInterfaceStyle: style), UITraitCollection(accessibilityContrast: hc), UITraitCollection(userInterfaceLevel: lvl)])
                var m: [String: [Double]] = [:]
                for (n, c) in colorNames { m[n] = rgba(c, t) }
                combos[key] = m
            }
        }
    }
    out["combinations"] = combos
    writeJSON(out, "colors.json")
}

// MARK: type
let categories: [(String, UIContentSizeCategory)] = [
    ("xSmall", .extraSmall), ("small", .small), ("medium", .medium), ("large", .large), ("xLarge", .extraLarge), ("xxLarge", .extraExtraLarge),
    ("xxxLarge", .extraExtraExtraLarge), ("AX1", .accessibilityMedium), ("AX2", .accessibilityLarge), ("AX3", .accessibilityExtraLarge),
    ("AX4", .accessibilityExtraExtraLarge), ("AX5", .accessibilityExtraExtraExtraLarge),
]
let styles: [(String, UIFont.TextStyle)] = [
    ("largeTitle", .largeTitle), ("title1", .title1), ("title2", .title2), ("title3", .title3), ("headline", .headline), ("body", .body),
    ("callout", .callout), ("subheadline", .subheadline), ("footnote", .footnote), ("caption1", .caption1), ("caption2", .caption2),
]
func weightOf(_ f: UIFont) -> Double {
    let tr = f.fontDescriptor.object(forKey: .traits) as? [UIFontDescriptor.TraitKey: Any]
    return (tr?[.weight] as? Double) ?? 0
}
/// 트래킹(pt/글자): 폰트 'trak' 테이블 track 0.0 을 포인트 크기로 보간한 값. 테이블이 없으면 NaN
func trackingOf(_ f: UIFont) -> Double {
    guard let data = CTFontCopyTable(f as CTFont, CTFontTableTag(kCTFontTableTrak), []) as Data? else { return .nan }
    func u16(_ o: Int) -> Int { Int(data[o]) << 8 | Int(data[o + 1]) }
    func i16(_ o: Int) -> Int { let v = u16(o); return v > 32767 ? v - 65536 : v }
    func u32(_ o: Int) -> Int { u16(o) << 16 | u16(o + 2) }
    let horiz = u16(6)
    let nTracks = u16(horiz), nSizes = u16(horiz + 2), sizeTable = u32(horiz + 4)
    var sizes: [Double] = []
    for i in 0..<nSizes { sizes.append(Double(u32(sizeTable + i * 4)) / 65536) }
    for t in 0..<nTracks {
        let e = horiz + 8 + t * 8
        if u32(e) != 0 { continue }
        let off = u16(e + 6)
        let vals = (0..<nSizes).map { Double(i16(off + $0 * 2)) }
        let ps = Double(f.pointSize)
        var v = vals.first!
        if ps >= sizes.last! { v = vals.last! } else if ps > sizes.first! {
            let k = sizes.lastIndex { $0 <= ps }!
            v = vals[k] + (vals[k + 1] - vals[k]) * (ps - sizes[k]) / (sizes[k + 1] - sizes[k])
        }
        return v / Double(CTFontGetUnitsPerEm(f as CTFont)) * ps
    }
    return .nan
}
func trackingJSON(_ f: UIFont) -> Any { let t = trackingOf(f); return t.isFinite ? r(CGFloat(t)) : "n/a" }
func dumpType() {
    var out: [String: Any] = ["os": UIDevice.current.systemVersion, "categories": categories.map { $0.0 }, "styles": styles.map { $0.0 }]
    var tbl: [String: [String: Any]] = [:]
    for (cn, cat) in categories {
        var row: [String: Any] = [:]
        for (sn, st) in styles {
            let tc = UITraitCollection(preferredContentSizeCategory: cat)
            let f = UIFont.preferredFont(forTextStyle: st, compatibleWith: tc)
            let emph = UIFont(descriptor: UIFontDescriptor.preferredFontDescriptor(withTextStyle: st, compatibleWith: tc).withSymbolicTraits(.traitBold) ?? f.fontDescriptor, size: 0)
            row[sn] = [
                "size": r(f.pointSize), "weight": weightOf(f), "lineHeight": r(f.lineHeight), "leading": r(f.leading),
                "tracking": trackingJSON(f), "name": f.fontName,
                "emphasized": ["weight": weightOf(emph), "lineHeight": r(emph.lineHeight), "tracking": trackingJSON(emph)],
            ]
        }
        tbl[cn] = row
    }
    out["table"] = tbl
    writeJSON(out, "type.json")
}

// MARK: metrics
func fr(_ v: UIView) -> [String: Double] { ["w": r(v.bounds.width), "h": r(v.bounds.height)] }
func dumpMetrics(_ win: UIWindow) {
    var m: [String: Any] = ["os": UIDevice.current.systemVersion, "screen": ["w": r(win.bounds.width), "h": r(win.bounds.height), "scale": Double(win.screen.scale)]]
    let vc = win.rootViewController!
    vc.view.layoutIfNeeded()
    m["safeAreaInsets"] = ["top": r(win.safeAreaInsets.top), "bottom": r(win.safeAreaInsets.bottom)]
    m["layoutMargins"] = ["top": r(vc.view.layoutMargins.top), "left": r(vc.view.layoutMargins.left)]
    m["readableContentWidth"] = r(vc.view.readableContentGuide.layoutFrame.width)
    func size(_ v: UIView) -> [String: Any] {
        let s = v.systemLayoutSizeFitting(CGSize(width: 402, height: 1000), withHorizontalFittingPriority: .fittingSizeLevel, verticalFittingPriority: .fittingSizeLevel)
        return ["w": r(s.width), "h": r(s.height), "cornerRadius": r(v.layer.cornerRadius), "intrinsic": ["w": r(v.intrinsicContentSize.width), "h": r(v.intrinsicContentSize.height)]]
    }
    var c: [String: Any] = [:]
    c["UISwitch"] = size(UISwitch())
    c["UISlider"] = size(UISlider())
    c["UIStepper"] = size(UIStepper())
    let seg = UISegmentedControl(items: ["One", "Two", "Three"]); c["UISegmentedControl"] = size(seg)
    c["UIProgressView"] = size(UIProgressView())
    c["UIActivityIndicator.medium"] = size(UIActivityIndicatorView(style: .medium))
    c["UIActivityIndicator.large"] = size(UIActivityIndicatorView(style: .large))
    let pc = UIPageControl(); pc.numberOfPages = 5; c["UIPageControl"] = size(pc)
    let tf = UITextField(); tf.borderStyle = .roundedRect; tf.text = "Text"; c["UITextField.roundedRect"] = size(tf)
    let dp = UIDatePicker(); dp.datePickerMode = .date; dp.preferredDatePickerStyle = .compact; c["UIDatePicker.compact"] = size(dp)
    var btn: [String: Any] = [:]
    let cfgs: [(String, UIButton.Configuration)] = [("plain", .plain()), ("gray", .gray()), ("tinted", .tinted()), ("filled", .filled()), ("glass", .glass()), ("prominentGlass", .prominentGlass())]
    for (n, base) in cfgs {
        for (sn, sz) in [("small", UIButton.Configuration.Size.small), ("medium", .medium), ("large", .large)] {
            for (cn, cs) in [("dynamic", UIButton.Configuration.CornerStyle.dynamic), ("capsule", .capsule), ("fixed", .fixed)] {
                var cfg = base; cfg.title = "Button"; cfg.buttonSize = sz; cfg.cornerStyle = cs
                let b = UIButton(configuration: cfg)
                win.addSubview(b); b.layoutIfNeeded()
                var e = size(b)
                e["bg.cornerRadius"] = r(b.configuration?.background.cornerRadius ?? -1)
                btn["\(n).\(sn).\(cn)"] = e
                b.removeFromSuperview()
            }
        }
    }
    c["UIButton"] = btn
    m["controls"] = c
    let nb = UINavigationBar(frame: CGRect(x: 0, y: 0, width: 402, height: 44)); nb.sizeToFit()
    let tb = UITabBar(frame: CGRect(x: 0, y: 0, width: 402, height: 49)); tb.items = [UITabBarItem(title: "A", image: UIImage(systemName: "house"), tag: 0), UITabBarItem(title: "B", image: UIImage(systemName: "gear"), tag: 1)]; tb.sizeToFit()
    let tl = UIToolbar(frame: CGRect(x: 0, y: 0, width: 402, height: 44)); tl.sizeToFit()
    m["bars"] = ["UINavigationBar.inline": fr(nb), "UITabBar": fr(tb), "UIToolbar": fr(tl)]
    var lc = UICollectionLayoutListConfiguration(appearance: .insetGrouped)
    lc.headerMode = .none
    let layout = UICollectionViewCompositionalLayout.list(using: lc)
    let reg = UICollectionView.CellRegistration<UICollectionViewListCell, Int> { cell, _, i in var cf = cell.defaultContentConfiguration(); cf.text = "Row \(i)"; cell.contentConfiguration = cf }
    final class DS: NSObject, UICollectionViewDataSource {
        let reg: UICollectionView.CellRegistration<UICollectionViewListCell, Int>
        init(_ r: UICollectionView.CellRegistration<UICollectionViewListCell, Int>) { reg = r }
        func collectionView(_ c: UICollectionView, numberOfItemsInSection s: Int) -> Int { 3 }
        func collectionView(_ c: UICollectionView, cellForItemAt i: IndexPath) -> UICollectionViewCell { c.dequeueConfiguredReusableCell(using: reg, for: i, item: i.item) }
    }
    let ds = DS(reg)
    let cv = UICollectionView(frame: CGRect(x: 0, y: 100, width: 402, height: 600), collectionViewLayout: layout)
    cv.dataSource = ds; win.addSubview(cv); cv.layoutIfNeeded(); cv.reloadData(); cv.layoutIfNeeded()
    let cells = cv.visibleCells.sorted { $0.frame.minY < $1.frame.minY }
    m["insetGroupedList"] = ["cellFrames": cells.map { ["x": r($0.frame.minX), "y": r($0.frame.minY), "w": r($0.frame.width), "h": r($0.frame.height)] },
                             "cellCornerRadius": r(cells.first?.layer.cornerRadius ?? 0)]
    cv.removeFromSuperview()
    writeJSON(m, "metrics.json")
}

// MARK: scene (frames.json 기록)
func bgColor(_ n: String) -> UIColor {
    let t: [String: UIColor] = ["systemBackground": .systemBackground, "systemGroupedBackground": .systemGroupedBackground, "white": .white, "black": .black, "systemGray": .systemGray, "grey128": UIColor(white: 128.0 / 255, alpha: 1)]
    return t[n] ?? .systemBackground
}
var hosts: [UIViewController] = []
var pickers: [UIPickerView] = []
final class PickerHost: UIPickerView, UIPickerViewDataSource, UIPickerViewDelegate {
    let n: Int
    init(_ n: Int) { self.n = n; super.init(frame: .zero); dataSource = self; delegate = self }
    required init?(coder: NSCoder) { fatalError() }
    func numberOfComponents(in p: UIPickerView) -> Int { n }
    func pickerView(_ p: UIPickerView, numberOfRowsInComponent c: Int) -> Int { 24 }
    func pickerView(_ p: UIPickerView, titleForRow r: Int, forComponent c: Int) -> String? { "Item \(r)" }
}
func viewTree(_ v: UIView, _ depth: Int = 0) -> [[String: Any]] {
    let g = v.convert(v.bounds, to: nil)
    var out: [[String: Any]] = [["d": depth, "cls": String(describing: type(of: v)), "frame": [r(g.minX), r(g.minY), r(g.width), r(g.height)], "alpha": r(v.alpha), "bg": v.backgroundColor.map { "\($0)" } ?? ""]]
    for s in v.subviews { out += viewTree(s, depth + 1) }
    return out
}
func makeView(_ comp: String, _ p: [String: Any]) -> UIView? {
    switch comp {
    case "toggle": let s = UISwitch(); s.isOn = p["checked"] as? Bool ?? false; return s
    case "slider": let s = UISlider(); s.value = Float(p["value"] as? Double ?? 0.5); return s
    case "stepper": return UIStepper()
    case "pagecontrol": let s = UIPageControl(); s.numberOfPages = p["pages"] as? Int ?? 5; s.currentPage = p["current"] as? Int ?? 0; return s
    case "segmented": let s = UISegmentedControl(items: p["items"] as? [String] ?? ["One", "Two"]); s.selectedSegmentIndex = p["selected"] as? Int ?? 0; return s
    case "progress": let s = UIProgressView(); s.progress = Float(p["value"] as? Double ?? 0.5); return s
    case "button":
        let st = p["style"] as? String
        var c: UIButton.Configuration = st == "prominentGlass" ? .prominentGlass() : st == "filled" ? .filled() : st == "tinted" ? .tinted() : st == "gray" ? .gray() : st == "plain" ? .plain() : .glass()
        c.title = p["title"] as? String ?? "Button"
        if let sym = p["symbol"] as? String { c.image = UIImage(systemName: sym); if (p["iconOnly"] as? Bool) == true { c.title = nil } }
        if let sz = p["size"] as? String { c.buttonSize = sz == "small" ? .small : sz == "large" ? .large : .medium }
        if (p["circle"] as? Bool) == true { c.cornerStyle = .capsule }
        if (p["destructive"] as? Bool) == true { c.baseBackgroundColor = .systemRed; if st == "tinted" || st == "plain" || st == "gray" { c.baseForegroundColor = .systemRed } }
        let b = UIButton(configuration: c)
        if (p["disabled"] as? Bool) == true { b.isEnabled = false }
        return b
    case "menu":
        let popup = (p["popup"] as? Bool) == true
        var c = UIButton.Configuration.plain(); c.title = p["title"] as? String ?? "Actions"
        let b = UIButton(configuration: c)
        b.showsMenuAsPrimaryAction = true
        if popup {
            b.menu = UIMenu(children: ["Name", "Date", "Size"].enumerated().map { i, t in UIAction(title: t, state: i == 0 ? .on : .off) { _ in } })
            b.changesSelectionAsPrimaryAction = true
        } else {
            b.menu = UIMenu(title: "Manage photo", children: [
                UIMenu(options: .displayInline, children: [
                    UIAction(title: "Share", image: UIImage(systemName: "square.and.arrow.up")) { _ in },
                    UIAction(title: "Unavailable", attributes: .disabled) { _ in }]),
                UIMenu(options: .displayInline, children: [UIAction(title: "Delete", image: UIImage(systemName: "trash"), attributes: .destructive) { _ in }])])
        }
        if (p["open"] as? Bool) == true {
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) { b.performPrimaryAction() }
        }
        return b
    case "shape":
        let v = UIView(); v.backgroundColor = .black; v.layer.cornerRadius = CGFloat(p["radius"] as? Double ?? 0)
        v.layer.cornerCurve = (p["curve"] as? String) == "circular" ? .circular : .continuous; return v
    case "swiftui-shape":
        let r = CGFloat(p["radius"] as? Double ?? 0)
        let h = UIHostingController(rootView: RoundedRectangle(cornerRadius: r, style: (p["curve"] as? String) == "circular" ? .circular : .continuous).fill(Color.black))
        h.view.backgroundColor = .clear; hosts.append(h); return h.view
    case "swiftui-textfield":
        let style = p["style"] as? String ?? "roundedBorder"
        let text = p["text"] as? String ?? ""
        let ph = p["placeholder"] as? String ?? "Placeholder"
        let secure = p["secure"] as? Bool ?? false
        let editor = p["editor"] as? Bool ?? false
        let host = UIHostingController(rootView: FieldProbe(style: style, text: text, placeholder: ph, secure: secure, editor: editor))
        host.view.backgroundColor = .clear; hosts.append(host); return host.view
    case "patches": return PatchView()
    case "material":
        let styles: [String: UIBlurEffect.Style] = ["ultraThin": .systemUltraThinMaterial, "thin": .systemThinMaterial, "regular": .systemMaterial, "thick": .systemThickMaterial, "chrome": .systemChromeMaterial]
        return UIVisualEffectView(effect: UIBlurEffect(style: styles[p["style"] as? String ?? "regular"] ?? .systemMaterial))
    case "glass":
        let g = UIGlassEffect(style: (p["style"] as? String) == "clear" ? .clear : .regular)
        if let t = p["tint"] as? [Double], t.count >= 3 { g.tintColor = UIColor(red: t[0], green: t[1], blue: t[2], alpha: t.count > 3 ? t[3] : 1) }
        let v = UIVisualEffectView(effect: g)
        v.layer.cornerRadius = CGFloat(p["radius"] as? Double ?? 0); v.layer.cornerCurve = .continuous; v.clipsToBounds = true
        return v
    case "picker":
        let n = p["components"] as? Int ?? 1
        let v = PickerHost(n); v.selectRow(p["selected"] as? Int ?? 2, inComponent: 0, animated: false)
        pickers.append(v); return v
    case "searchbar":
        let b = UISearchBar(); b.placeholder = p["placeholder"] as? String ?? "Search"; b.text = p["text"] as? String
        b.searchBarStyle = (p["style"] as? String) == "minimal" ? .minimal : .prominent
        b.showsCancelButton = p["cancel"] as? Bool ?? false; return b
    case "searchtextfield":
        let t = UISearchTextField(); t.placeholder = p["placeholder"] as? String ?? "Search"; t.text = p["text"] as? String; return t
    case "datepicker":
        let dp = UIDatePicker()
        let styles: [String: UIDatePickerStyle] = ["inline": .inline, "compact": .compact, "wheels": .wheels]
        let modes: [String: UIDatePicker.Mode] = ["date": .date, "time": .time, "dateAndTime": .dateAndTime]
        dp.preferredDatePickerStyle = styles[p["style"] as? String ?? "inline"] ?? .inline
        dp.datePickerMode = modes[p["mode"] as? String ?? "date"] ?? .date
        var cal = Calendar(identifier: .gregorian); cal.timeZone = TimeZone(identifier: "GMT")!
        dp.calendar = cal; dp.timeZone = cal.timeZone; dp.locale = Locale(identifier: p["locale"] as? String ?? "en_US")
        dp.date = ISO8601DateFormatter().date(from: p["date"] as? String ?? "2026-11-20T09:41:00Z") ?? Date()
        return dp
    case "colorwell":
        let w = UIColorWell(); w.supportsAlpha = p["supportsAlpha"] as? Bool ?? true
        let c = p["color"] as? [Double] ?? [0.2, 0.78, 0.35, 1]
        w.selectedColor = UIColor(red: c[0], green: c[1], blue: c[2], alpha: c.count > 3 ? c[3] : 1); return w
    case "label": let l = UILabel(); l.text = p["text"] as? String ?? "Label"; return l
    default: return statusView(comp, p) ?? presentationView(comp, p)
    }
}
/// W3.8 상태 컴포넌트: indicator(UIKit), swiftui-progress, swiftui-cuv, tabbar-badge
func statusView(_ comp: String, _ p: [String: Any]) -> UIView? {
    func host<V: View>(_ v: V) -> UIView { let h = UIHostingController(rootView: v); h.view.backgroundColor = .clear; hosts.append(h); return h.view }
    switch comp {
    case "indicator":
        let a = UIActivityIndicatorView(style: (p["size"] as? String) == "large" ? .large : .medium)
        a.hidesWhenStopped = false; if (p["animating"] as? Bool ?? false) { a.startAnimating() }; return a
    case "swiftui-progress":
        let circ = (p["style"] as? String) == "circular"
        if let v = p["value"] as? Double {
            return circ ? host(ProgressView(value: v).progressViewStyle(.circular)) : host(ProgressView(value: v).progressViewStyle(.linear))
        }
        return circ ? host(ProgressView().progressViewStyle(.circular)) : host(ProgressView().progressViewStyle(.linear))
    case "swiftui-cuv":
        if (p["actions"] as? Bool ?? false) {
            return host(ContentUnavailableView {
                Label(p["title"] as? String ?? "No Results", systemImage: "magnifyingglass")
            } description: { Text(p["description"] as? String ?? "Try a new search.") } actions: { Button("Try Again") {}.buttonStyle(.borderedProminent) })
        }
        return host(ContentUnavailableView(p["title"] as? String ?? "No Results", systemImage: "magnifyingglass", description: Text(p["description"] as? String ?? "Try a new search.")))
    case "tabbar-badge":
        let t = UITabBar(); let vals = p["badges"] as? [String] ?? ["1", "12", "99+", ""]
        t.items = vals.enumerated().map { i, b in let it = UITabBarItem(title: "T\(i)", image: UIImage(systemName: "circle"), tag: i); it.badgeValue = b.isEmpty ? nil : b; return it }
        if (p["dot"] as? Bool ?? false) { t.items?[0].badgeValue = "" }
        t.selectedItem = t.items?.first; return t
    default: return listView(comp, p) ?? navBarView(comp, p) ?? tabBarView(comp, p) ?? splitProbeView(comp, p)
    }
}
struct FieldProbe: View {
    let style: String; let placeholder: String; let secure: Bool; let editor: Bool
    @State var text: String
    init(style: String, text: String, placeholder: String, secure: Bool, editor: Bool) {
        self.style = style; self.placeholder = placeholder; self.secure = secure; self.editor = editor; _text = State(initialValue: text)
    }
    var body: some View {
        if editor { TextEditor(text: $text).scrollContentBackground(.hidden) }
        else if secure { if style == "plain" { SecureField(placeholder, text: $text).textFieldStyle(.plain) } else { SecureField(placeholder, text: $text).textFieldStyle(.roundedBorder) } }
        else if style == "plain" { TextField(placeholder, text: $text).textFieldStyle(.plain) }
        else { TextField(placeholder, text: $text).textFieldStyle(.roundedBorder) }
    }
}
/// 머티리얼 측정용 백드롭: 행1 black|grey128|white, 행2 green|blue|yellow, 행3 black|white 분할, 행4 red|cyan|magenta (행 높이 = 높이/4)
final class PatchView: UIView {
    static let rows: [[UIColor]] = {
        func c(_ r: Int, _ g: Int, _ b: Int) -> UIColor { UIColor(red: CGFloat(r) / 255, green: CGFloat(g) / 255, blue: CGFloat(b) / 255, alpha: 1) }
        return [[c(0, 0, 0), c(128, 128, 128), c(255, 255, 255)], [c(0, 255, 0), c(0, 0, 255), c(255, 255, 0)], [c(0, 0, 0), c(0, 0, 0), c(255, 255, 255)], [c(255, 0, 0), c(0, 255, 255), c(255, 0, 255)]]
    }()
    override func draw(_ rect: CGRect) {
        let rh = bounds.height / 4
        for (i, row) in PatchView.rows.enumerated() {
            let n = i == 2 ? 2 : 3
            let cols = i == 2 ? [row[0], row[2]] : row
            for (j, col) in cols.enumerated() {
                col.setFill(); UIRectFill(CGRect(x: bounds.width * CGFloat(j) / CGFloat(n), y: rh * CGFloat(i), width: bounds.width / CGFloat(n), height: rh))
            }
        }
    }
}
var patchesBehind = false
func runScene(_ win: UIWindow) {
    if let a = (try? JSONSerialization.jsonObject(with: FileManager.default.contents(atPath: sceneFile) ?? Data()) as? [String: Any])?["appearance"] as? String { win.overrideUserInterfaceStyle = a == "dark" ? .dark : .light }
    guard let d = FileManager.default.contents(atPath: sceneFile), let sc = try? JSONSerialization.jsonObject(with: d) as? [String: Any] else { writeJSON(["error": "scene not readable: \(sceneFile)"], "frames.json"); return }
    let root = win.rootViewController!.view!
    root.backgroundColor = bgColor(sc["background"] as? String ?? "systemBackground")
    var views: [(String, UIView)] = []
    var skipped: [String] = []
    patchesBehind = (sc["elements"] as? [[String: Any]])?.first?["component"] as? String == "patches"
    for e in sc["elements"] as? [[String: Any]] ?? [] {
        let id = e["id"] as? String ?? ""
        guard let comp = e["component"] as? String, let f = e["frame"] as? [Double], f.count == 4,
              let v = makeView(comp, e["params"] as? [String: Any] ?? [:]) else { skipped.append(id); continue }
        v.frame = CGRect(x: f[0], y: f[1], width: f[2], height: f[3]); root.addSubview(v); views.append((id, v))
    }
    root.layoutIfNeeded()
    if let sh = sc["sheet"] as? [String: Any] { presentSheet(win, sh, sc); return }
    for pk in pickers {
        pk.layoutIfNeeded()
        writeJSON(["rowHeight": (0..<pk.numberOfComponents).map { r(pk.rowSize(forComponent: $0).height) }, "rowWidth": (0..<pk.numberOfComponents).map { r(pk.rowSize(forComponent: $0).width) }, "tree": viewTree(pk)], "picker.json")
    }
    if (sc["present"] as? String) == "colorpicker" {
        let cp = UIColorPickerViewController(); cp.supportsAlpha = true; cp.selectedColor = UIColor(red: 0.2, green: 0.78, blue: 0.35, alpha: 1)
        win.rootViewController!.present(cp, animated: false)
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
            writeJSON(["tree": viewTree(cp.view), "presentedFrame": { let g = cp.view.convert(cp.view.bounds, to: nil); return [r(g.minX), r(g.minY), r(g.width), r(g.height)] }()], "colorpicker.json")
        }
    }
    let els: [[String: Any]] = views.map { id, v in
        let g = v.convert(v.bounds, to: nil)
        var d: [String: Any] = ["id": id, "frame": [r(g.minX), r(g.minY), r(g.width), r(g.height)], "intrinsic": [r(v.intrinsicContentSize.width), r(v.intrinsicContentSize.height)]]
        if let b = v as? UIButton, let f = b.titleLabel?.font { d["labelFont"] = r(f.pointSize) }
        if let s = v as? UISlider {
            let tr = s.trackRect(forBounds: s.bounds), th = s.thumbRect(forBounds: s.bounds, trackRect: tr, value: s.value)
            let t = s.convert(tr, to: nil), h = s.convert(th, to: nil)
            d["track"] = [r(t.minX), r(t.minY), r(t.width), r(t.height)]; d["thumb"] = [r(h.minX), r(h.minY), r(h.width), r(h.height)]
        }
        return d
    }
    writeJSON(["id": sc["id"] ?? "", "canvas": sc["canvas"] ?? [:], "density": sc["density"] ?? 3, "elements": els, "skipped": skipped], "frames.json")
}

/// W4.8 시트: 장면 json 최상위 "sheet":{"detent":"medium|large","grabber":bool,"title":str,"selected":bool}.
/// 표현 후 frames.json 에 시트 프레임·프레젠팅 뷰 변형·모서리 반경·뷰 트리 기록. 장면 변형(다크 등)은 장면 appearance.
final class SheetVC: UIViewController {
    let titleText: String
    init(_ t: String) { titleText = t; super.init(nibName: nil, bundle: nil) }
    required init?(coder: NSCoder) { fatalError() }
    override func viewDidLoad() {
        let l = UILabel(); l.text = titleText; l.font = .systemFont(ofSize: 17, weight: .semibold); l.textAlignment = .center
        l.frame = CGRect(x: 0, y: 28, width: 402, height: 24); l.autoresizingMask = [.flexibleWidth]; view.addSubview(l)
    }
}
func configSheet(_ vc: UIViewController, _ sh: [String: Any]) -> UISheetPresentationController? {
    vc.modalPresentationStyle = .pageSheet
    guard let sp = vc.sheetPresentationController else { return nil }
    sp.detents = [.medium(), .large()]
    sp.prefersGrabberVisible = sh["grabber"] as? Bool ?? true
    sp.selectedDetentIdentifier = (sh["detent"] as? String) == "large" ? .large : .medium
    return sp
}
func presentSheet(_ win: UIWindow, _ sh: [String: Any], _ sc: [String: Any]) {
    let host = win.rootViewController!
    let vc = SheetVC(sh["title"] as? String ?? "Sheet")
    _ = configSheet(vc, sh)
    if sh["stripes"] as? Bool == true {
        let cols: [UIColor] = [.systemRed, .systemGreen, .systemBlue, .systemYellow, .black, .white]
        for (i, c) in cols.enumerated() { let v = UIView(frame: CGRect(x: 0, y: 400 + CGFloat(i) * 80, width: 402, height: 80)); v.backgroundColor = c; host.view.addSubview(v) }
    }
    host.present(vc, animated: false) {
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) {
            let pv = vc.view.superview ?? vc.view!
            let g = pv.convert(pv.bounds, to: nil)
            let cont = vc.presentationController?.containerView ?? win
            let hv = host.view!
            writeJSON(["id": sc["id"] ?? "", "canvas": sc["canvas"] ?? [:], "density": sc["density"] ?? 3,
                       "sheet": ["frame": [r(g.minX), r(g.minY), r(g.width), r(g.height)], "cornerRadius": r(vc.view.layer.cornerRadius),
                                 "maskedCorners": vc.view.layer.maskedCorners.rawValue,
                                 "presentingTransform": [Double(hv.transform.a), Double(hv.transform.d), Double(hv.transform.tx), Double(hv.transform.ty)],
                                 "presentingFrame": [r(hv.frame.minX), r(hv.frame.minY), r(hv.frame.width), r(hv.frame.height)],
                                 "tree": viewTree(cont)], "elements": [], "skipped": []], "frames.json")
        }
    }
}
/// W4.8 시트 모션: 표현(present) / detent 변경 / 프로그램 해제 / 드래그 해제 취소 의 CA 로그. 마커 줄로 구간 구분.
func runSheetMotion(_ win: UIWindow) {
    let host = win.rootViewController!
    host.view.backgroundColor = .systemBackground
    let vc = SheetVC("Sheet")
    let sp = configSheet(vc, ["detent": "medium"])
    func mark(_ n: String) { MotionLog.lines.append("{\"marker\":\"\(n)\",\"t\":\(r(CGFloat(CACurrentMediaTime() - MotionLog.t0)))}") }
    func step(_ i: Int, _ block: @escaping () -> Void) { DispatchQueue.main.asyncAfter(deadline: .now() + 1.0 + Double(i) * 1.5, execute: block) }
    step(0) { mark("sheet.present"); host.present(vc, animated: true) }
    step(1) { mark("sheet.medium->large"); sp?.animateChanges { sp?.selectedDetentIdentifier = .large } }
    step(2) { mark("sheet.large->medium"); sp?.animateChanges { sp?.selectedDetentIdentifier = .medium } }
    step(3) { mark("sheet.dismiss"); vc.dismiss(animated: true) }
    step(4) { MotionLog.flush("sheet-motion.jsonl"); exit(0) }
}

/// W4.3 검색창 모션: 취소 버튼 등장/퇴장(setShowsCancelButton animated) 과 포커스 진입의 CA 로그.
func runSearchMotion(_ win: UIWindow) {
    let root = win.rootViewController!.view!
    root.backgroundColor = .systemBackground
    let b = UISearchBar(frame: CGRect(x: 0, y: 200, width: 402, height: 56)); b.placeholder = "Search"; root.addSubview(b)
    root.layoutIfNeeded()
    func mark(_ n: String) { MotionLog.lines.append("{\"marker\":\"\(n)\",\"t\":\(r(CGFloat(CACurrentMediaTime() - MotionLog.t0)))}") }
    func step(_ i: Int, _ block: @escaping () -> Void) { DispatchQueue.main.asyncAfter(deadline: .now() + 1.0 + Double(i) * 1.5, execute: block) }
    step(0) { mark("search.cancel.show"); b.setShowsCancelButton(true, animated: true) }
    step(1) { mark("search.cancel.hide"); b.setShowsCancelButton(false, animated: true) }
    step(2) { mark("search.focus"); b.becomeFirstResponder() }
    step(3) { mark("search.unfocus"); b.resignFirstResponder() }
    step(4) { MotionLog.flush("search-motion.jsonl"); exit(0) }
}


/// 검색창 지우기 버튼(x) 모션: 실제 타이핑(axe)으로 구동, 프레임마다 지우기 버튼의 프레젠테이션 알파·스케일·프레임을 `search-clear-frames.jsonl`, CA 추가 로그를 `search-clear.jsonl` 에 0.5초마다 덮어쓴다.
final class ClearSampler {
    var rows: [String] = []
    weak var bar: UISearchBar?
    func find(_ v: UIView, _ out: inout [UIView]) { for s in v.subviews { if String(describing: type(of: s)).contains("ClearButton") { out.append(s) }; find(s, &out) } }
    @objc func tick() {
        guard let bar = bar else { return }
        var cs: [UIView] = []; find(bar, &cs)
        let t = r(CGFloat(CACurrentMediaTime() - MotionLog.t0))
        let tf = bar.searchTextField
        var d: [String: Any] = ["t": t, "n": cs.count, "text": tf.text ?? "", "textRect": { let q = tf.textRect(forBounds: tf.bounds); return [r(q.minX), r(q.minY), r(q.width), r(q.height)] }(), "tfFrame": [r(tf.frame.minX), r(tf.frame.minY), r(tf.frame.width), r(tf.frame.height)]]
        if let c = cs.first {
            let pl = c.layer.presentation() ?? c.layer
            let g = c.convert(c.bounds, to: nil)
            d["alpha"] = r(pl.opacity.isFinite ? CGFloat(pl.opacity) : 0); d["hidden"] = c.isHidden
            d["sx"] = r(CGFloat(pl.transform.m11)); d["sy"] = r(CGFloat(pl.transform.m22))
            d["frame"] = [r(g.minX), r(g.minY), r(g.width), r(g.height)]
            d["cls"] = String(describing: type(of: c))
            var subs: [[String: Any]] = []
            func walk(_ v: UIView, _ depth: Int) {
                let l = v.layer.presentation() ?? v.layer
                subs.append(["c": String(describing: type(of: v)), "d": depth, "a": r(CGFloat(l.opacity)), "sx": r(CGFloat(l.transform.m11)), "ma": r(CGFloat(v.layer.opacity)), "msx": r(CGFloat(v.layer.transform.m11)), "va": r(v.alpha)])
                for s in v.subviews { walk(s, depth + 1) }
            }
            walk(c, 0)
            d["subs"] = subs
            var lay: [[String: Any]] = []
            func lw(_ l: CALayer, _ depth: Int) {
                let q = l.presentation() ?? l
                lay.append(["c": String(describing: type(of: l)), "v": l.delegate.map { String(describing: type(of: $0)) } ?? "", "d": depth, "a": r(CGFloat(q.opacity)), "sx": r(CGFloat(q.transform.m11)), "n": l.animationKeys()?.count ?? 0])
                for s in l.sublayers ?? [] { lw(s, depth + 1) }
            }
            lw(c.layer, 0)
            d["lay"] = lay
            var up: [[String: Any]] = []
            var cur: UIView? = c.superview
            while let u = cur, u !== bar { let l = u.layer.presentation() ?? u.layer; up.append(["c": String(describing: type(of: u)), "a": r(CGFloat(l.opacity)), "sx": r(CGFloat(l.transform.m11))]); cur = u.superview }
            d["up"] = up
        }
        if let data = try? JSONSerialization.data(withJSONObject: d, options: [.sortedKeys]), let s = String(data: data, encoding: .utf8) { rows.append(s) }
    }
    func flush() {
        try? FileManager.default.createDirectory(atPath: outDir, withIntermediateDirectories: true)
        try? (rows.joined(separator: "\n") + "\n").write(toFile: outDir + "/search-clear-frames.jsonl", atomically: true, encoding: .utf8)
        MotionLog.flush("search-clear.jsonl")
    }
}
let clearSampler = ClearSampler()
func runSearchClear(_ win: UIWindow) {
    let root = win.rootViewController!.view!
    root.backgroundColor = .systemBackground
    let b = UISearchBar(frame: CGRect(x: 0, y: 200, width: 402, height: 56)); b.placeholder = "Search"; b.showsCancelButton = false; root.addSubview(b)
    root.layoutIfNeeded()
    clearSampler.bar = b
    let dl = CADisplayLink(target: clearSampler, selector: #selector(ClearSampler.tick)); dl.add(to: .main, forMode: .common)
    Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { _ in clearSampler.flush() }
    DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) { b.becomeFirstResponder() }
}


/// 검색창 취소 버튼 모션: 필드 포커스(탭)로 setShowsCancelButton(true, animated) / 취소 탭으로 해제. 프레임마다 필드·버튼 계열 뷰의 프레젠테이션 값을 `search-cancel-frames.jsonl`, CA 로그를 `search-cancel.jsonl` 에 덮어쓴다.
final class CancelSampler: NSObject, UISearchBarDelegate {
    var rows: [String] = []
    weak var bar: UISearchBar?
    func searchBarTextDidBeginEditing(_ b: UISearchBar) { b.setShowsCancelButton(true, animated: true) }
    func searchBarCancelButtonClicked(_ b: UISearchBar) { b.text = ""; b.setShowsCancelButton(false, animated: true); b.resignFirstResponder() }
    func pv(_ v: UIView) -> [String: Any] {
        let l = v.layer.presentation() ?? v.layer
        let g = v.superview.map { l.convert(l.bounds, to: $0.layer.presentation() ?? $0.layer) } ?? l.frame
        return ["c": String(describing: type(of: v)), "x": r(g.minX), "y": r(g.minY), "w": r(g.width), "h": r(g.height), "a": r(CGFloat(l.opacity)), "sx": r(CGFloat(l.transform.m11)), "hid": v.isHidden]
    }
    @objc func tick() {
        guard let bar = bar else { return }
        var out: [[String: Any]] = [pv(bar.searchTextField)]
        func walk(_ v: UIView, _ d: Int) {
            for s in v.subviews {
                let n = String(describing: type(of: s))
                if n.contains("Button") || n.contains("Cancel") || n.contains("SDF") || n.contains("Glass") { var e = pv(s); e["d"] = d; out.append(e) }
                walk(s, d + 1)
            }
        }
        walk(bar, 0)
        let d: [String: Any] = ["t": r(CGFloat(CACurrentMediaTime() - MotionLog.t0)), "bar": [r(bar.frame.width)], "v": out]
        if let data = try? JSONSerialization.data(withJSONObject: d, options: [.sortedKeys]), let s = String(data: data, encoding: .utf8) { rows.append(s) }
    }
    func flush() {
        try? FileManager.default.createDirectory(atPath: outDir, withIntermediateDirectories: true)
        try? (rows.joined(separator: "\n") + "\n").write(toFile: outDir + "/search-cancel-frames.jsonl", atomically: true, encoding: .utf8)
        MotionLog.flush("search-cancel.jsonl")
    }
}
let cancelSampler = CancelSampler()
func runSearchCancel(_ win: UIWindow) {
    let root = win.rootViewController!.view!
    root.backgroundColor = .systemBackground
    let b = UISearchBar(frame: CGRect(x: 0, y: 200, width: 402, height: 56)); b.placeholder = "Search"; b.delegate = cancelSampler; root.addSubview(b)
    root.layoutIfNeeded()
    cancelSampler.bar = b
    let dl = CADisplayLink(target: cancelSampler, selector: #selector(CancelSampler.tick)); dl.add(to: .main, forMode: .common)
    Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { _ in cancelSampler.flush() }
}

// MARK: motion (CALayer.add(_:forKey:) swizzle, 공개 API 관찰)
enum MotionLog {
    static var lines: [String] = []
    static let t0 = CACurrentMediaTime()
    static func path(_ l: CALayer) -> String {
        var parts: [String] = []; var cur: CALayer? = l
        while let c = cur { parts.append(String(describing: type(of: c))); cur = c.superlayer }
        return parts.reversed().suffix(5).joined(separator: ">")
    }
    static func fin(_ x: Double) -> Any { x.isFinite ? x : "\(x)" }
    static func rec(_ layer: CALayer, _ a: CAAnimation, _ key: String?) {
        var d: [String: Any] = ["t": r(CGFloat(CACurrentMediaTime() - t0)), "layer": String(describing: type(of: layer)), "path": path(layer), "key": key ?? "",
                                "class": String(describing: type(of: a)), "duration": fin(a.duration)]
        if let v = layer.delegate as? UIView { d["view"] = String(describing: type(of: v)) }
        if let b = a as? CABasicAnimation {
            d["keyPath"] = b.keyPath ?? ""
            if let tf = b.timingFunction {
                var c: [Double] = []; var p = [Float](repeating: 0, count: 2)
                for i in 1...2 { tf.getControlPoint(at: i, values: &p); c += [Double(p[0]), Double(p[1])] }
                d["timingControlPoints"] = c
            }
            d["from"] = "\(b.fromValue ?? "nil")"; d["to"] = "\(b.toValue ?? "nil")"; d["by"] = "\(b.byValue ?? "nil")"
        }
        if let s = a as? CASpringAnimation {
            d["mass"] = fin(s.mass); d["stiffness"] = fin(s.stiffness); d["damping"] = fin(s.damping); d["initialVelocity"] = fin(s.initialVelocity); d["settlingDuration"] = fin(s.settlingDuration)
        }
        if let k = a as? CAKeyframeAnimation { d["keyPath"] = k.keyPath ?? ""; d["keyTimes"] = k.keyTimes?.map { $0.doubleValue } ?? []; d["values"] = (k.values ?? []).prefix(12).map { "\($0)" } }
        if let g = a as? CAAnimationGroup { d["children"] = g.animations?.count ?? 0 }
        if let data = try? JSONSerialization.data(withJSONObject: d, options: [.sortedKeys]), let s = String(data: data, encoding: .utf8) { lines.append(s) }
    }
    static func flush(_ name: String) {
        try? FileManager.default.createDirectory(atPath: outDir, withIntermediateDirectories: true)
        try? (lines.joined(separator: "\n") + "\n").write(toFile: outDir + "/" + name, atomically: true, encoding: .utf8)
    }
}
extension CALayer {
    @objc func probe_add(_ a: CAAnimation, forKey k: String?) {
        MotionLog.rec(self, a, k)
        probe_add(a, forKey: k)
        if let g = a as? CAAnimationGroup { for c in g.animations ?? [] { MotionLog.rec(self, c, (k ?? "") + "/group") } }
    }
}
func installSwizzle() {
    let o = class_getInstanceMethod(CALayer.self, #selector(CALayer.add(_:forKey:)))!
    let s = class_getInstanceMethod(CALayer.self, #selector(CALayer.probe_add(_:forKey:)))!
    method_exchangeImplementations(o, s)
}
func runMotion(_ win: UIWindow) {
    let root = win.rootViewController!.view!
    root.backgroundColor = .systemBackground
    let sw = UISwitch(frame: CGRect(x: 100, y: 200, width: 51, height: 31)); root.addSubview(sw)
    let sl = UISlider(frame: CGRect(x: 40, y: 300, width: 300, height: 30)); root.addSubview(sl)
    let sg = UISegmentedControl(items: ["One", "Two", "Three"]); sg.frame = CGRect(x: 40, y: 380, width: 300, height: 32); root.addSubview(sg)
    var gc = UIButton.Configuration.glass(); gc.title = "Glass"
    let gb = UIButton(configuration: gc, primaryAction: nil); gb.frame = CGRect(x: 40, y: 460, width: 120, height: 44); root.addSubview(gb)
    let box = UIView(frame: CGRect(x: 40, y: 560, width: 50, height: 50)); box.backgroundColor = .systemBlue; root.addSubview(box)
    root.layoutIfNeeded()
    func step(_ i: Int, _ block: @escaping () -> Void) { DispatchQueue.main.asyncAfter(deadline: .now() + 1.0 + Double(i) * 1.5, execute: block) }
    func mark(_ n: String) { MotionLog.lines.append("{\"marker\":\"\(n)\",\"t\":\(r(CGFloat(CACurrentMediaTime() - MotionLog.t0)))}") }
    step(0) { mark("switch.on"); sw.setOn(true, animated: true); sw.sendActions(for: .valueChanged) }
    step(1) { mark("switch.off"); sw.setOn(false, animated: true) }
    step(2) { mark("slider.set"); sl.setValue(0.9, animated: true) }
    step(3) { mark("segmented.select"); sg.selectedSegmentIndex = 2 }
    step(4) { mark("segmented.select2"); sg.selectedSegmentIndex = 0 }
    step(5) { mark("uiview.spring"); UIView.animate(springDuration: 0.5, bounce: 0.3) { box.frame.origin.x = 200 } }
    step(6) { mark("uiview.springDamped"); UIView.animate(withDuration: 0.6, delay: 0, usingSpringWithDamping: 0.7, initialSpringVelocity: 0.5, options: []) { box.frame.origin.x = 40 } }
    step(7) { mark("uiview.ease"); UIView.animate(withDuration: 0.3, delay: 0, options: .curveEaseInOut) { box.alpha = 0.3 } }
    step(8) { mark("button.press"); gb.isHighlighted = true }
    step(9) { mark("button.release"); gb.isHighlighted = false }
    step(10) { MotionLog.flush("motion.jsonl"); exit(0) }
}

// MARK: app
class VC: UIViewController {}
@main class AppDelegate: UIResponder, UIApplicationDelegate {
    var window: UIWindow?
    func application(_ app: UIApplication, didFinishLaunchingWithOptions o: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        if mode == "motion" || mode == "motion-sheet" || mode == "motion-search" || mode == "search-clear" || mode == "search-cancel" || mode == "motion-presentation" || mode == "motion-tabbar" { installSwizzle() }
        return true
    }
}
/// iOS 27 은 씬 수명주기 미채택 앱을 실행 시 중단하므로 창은 씬에서 만든다.
@objc(SceneDelegate) class SceneDelegate: UIResponder, UIWindowSceneDelegate {
    var window: UIWindow?
    func scene(_ scene: UIScene, willConnectTo session: UISceneSession, options: UIScene.ConnectionOptions) {
        guard let ws = scene as? UIWindowScene else { return }
        let w = UIWindow(windowScene: ws); w.rootViewController = VC(); w.makeKeyAndVisible(); window = w
        (UIApplication.shared.delegate as? AppDelegate)?.window = w
        DispatchQueue.main.async {
            switch mode {
            case "dump-colors": dumpColors(); exit(0)
            case "dump-type": dumpType(); exit(0)
            case "dump-metrics": dumpMetrics(w); exit(0)
            case "scene": runScene(w)
            case "slider-live": runSliderLive(w)
            case "ctrl-live": runCtrlLive(w)
            case "motion": runMotion(w)
            case "motion-sheet": runSheetMotion(w)
            case "motion-search": runSearchMotion(w)
            case "search-clear": runSearchClear(w)
            case "search-cancel": runSearchCancel(w)
            case "motion-presentation": runPresentationMotion(w)
            case "motion-tabbar": runMotionTabBar(w)
            default: writeJSON(["error": "unknown mode \(mode)"], "error.json"); exit(2)
            }
        }
    }
}
