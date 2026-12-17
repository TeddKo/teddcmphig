import UIKit

// W5.2 탭 바·툴바 장면: iOS 26 UITabBarController(떠 있는 글래스 플래터, 배지, UISearchTab, tabBarMinimizeBehavior) 와 UINavigationController 하단 UIToolbar.
// makeView 의 default 분기에서 호출된다. 뷰 트리(클래스명·윈도 좌표 프레임·알파)는 tabbar-tree.json / toolbar-tree.json 에 기록한다.
//
// uikit-tabbar params: tabs(Int, 일반 탭 수), selected(Int; tabs 와 같으면 검색 탭), badge(Int, 해당 탭 배지 값, 0 이하면 없음), search(Bool, UISearchTab 추가),
//   minimize(Bool, .onScrollDown), scroll(Double, pt; 지정 시 콘텐츠를 그만큼 스크롤), plain(Bool, 행 없는 빈 콘텐츠 - 글래스 뒤 배경을 우리 장면과 같게)
// uikit-toolbar params: title(String, 가운데 상태 텍스트), plain(Bool)

final class ProbeTable: UITableViewController {
    static var rows = 60
    override func viewDidLoad() { super.viewDidLoad(); if patchesBehind { tableView.backgroundColor = .clear } }
    override func numberOfSections(in t: UITableView) -> Int { 1 }
    override func tableView(_ t: UITableView, numberOfRowsInSection s: Int) -> Int { ProbeTable.rows }
    override func tableView(_ t: UITableView, cellForRowAt i: IndexPath) -> UITableViewCell {
        let c = UITableViewCell(style: .default, reuseIdentifier: nil)
        var cf = c.defaultContentConfiguration(); cf.text = "Row \(i.row)"; c.contentConfiguration = cf
        return c
    }
}

func collectTree(_ v: UIView, _ depth: Int, _ filter: (UIView) -> Bool, _ out: inout [[String: Any]]) {
    let g = v.convert(v.bounds, to: nil)
    var a: CGFloat = 1; var cur: UIView? = v
    while let c = cur { a *= c.alpha; if c.isHidden { a = 0 }; cur = c.superview }
    if filter(v) {
        var d: [String: Any] = ["d": depth, "cls": String(describing: type(of: v)), "frame": [r(g.minX), r(g.minY), r(g.width), r(g.height)], "alpha": r(a), "radius": r(v.layer.cornerRadius)]
        if let l = v as? UILabel { d["text"] = l.text ?? ""; d["font"] = r(l.font.pointSize); d["weight"] = r(l.font.fontDescriptor.object(forKey: .traits).flatMap { ($0 as? [UIFontDescriptor.TraitKey: Any])?[.weight] as? CGFloat } ?? 0) }
        if let i = v as? UIImageView, let im = i.image { d["image"] = [r(im.size.width), r(im.size.height)] }
        out.append(d)
    }
    for s in v.subviews { collectTree(s, depth + 1, filter, &out) }
}

final class TabBarHost: UIView {
    let tbc = UITabBarController()
    let scroll: Double?
    init(tabs: Int, selected: Int, badge: Int, search: Bool, minimize: Bool, scroll: Double?) {
        self.scroll = scroll
        super.init(frame: .zero)
        let names = ["house", "magnifyingglass.circle", "bell", "person", "star"]
        let titles = ["Home", "Explore", "Alerts", "Profile", "Saved"]
        var items: [UITab] = (0..<tabs).map { i in
            let vc = ProbeTable(style: .plain); vc.title = titles[i]
            let t = UITab(title: titles[i], image: UIImage(systemName: names[i]), identifier: "t\(i)") { _ in vc }
            if badge > 0 && i == 1 { t.badgeValue = "\(badge)" }
            return t
        }
        if search { items.append(UISearchTab { _ in let vc = ProbeTable(style: .plain); vc.title = "Search"; return vc }) }
        tbc.tabs = items
        if patchesBehind { tbc.view.backgroundColor = .clear }
        if minimize { tbc.tabBarMinimizeBehavior = .onScrollDown }
        tbc.selectedTab = selected < items.count ? items[selected] : items.last
        if let parent = (UIApplication.shared.delegate as? AppDelegate)?.window?.rootViewController {
            parent.addChild(tbc); tbc.view.frame = bounds; tbc.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]; addSubview(tbc.view); tbc.didMove(toParent: parent)
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { self.run() }
    }
    required init?(coder: NSCoder) { fatalError() }
    func run() {
        tbc.view.frame = bounds; tbc.view.layoutIfNeeded()
        if let s = scroll, let t = (tbc.selectedViewController as? ProbeTable) ?? (tbc.selectedViewController as? UINavigationController)?.topViewController as? ProbeTable {
            t.tableView.setContentOffset(CGPoint(x: 0, y: -t.tableView.adjustedContentInset.top + s), animated: true)
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { self.dump() }
        } else { dump() }
    }
    func dump() {
        var out: [[String: Any]] = []
        collectTree(tbc.tabBar, 0, { _ in true }, &out)
        let tb = tbc.tabBar.convert(tbc.tabBar.bounds, to: nil)
        writeJSON(["tabBarFrame": [r(tb.minX), r(tb.minY), r(tb.width), r(tb.height)], "safeBottom": r(window?.safeAreaInsets.bottom ?? 0), "views": out], "tabbar-tree.json")
    }
}

final class ToolbarHost: UIView {
    let nav: UINavigationController
    init(title: String) {
        let vc = ProbeTable(style: .plain); vc.title = "Photos"
        let share = UIBarButtonItem(image: UIImage(systemName: "square.and.arrow.up"), style: .plain, target: nil, action: nil)
        let del = UIBarButtonItem(image: UIImage(systemName: "trash"), style: .plain, target: nil, action: nil)
        let label = UIBarButtonItem(title: title, style: .plain, target: nil, action: nil)
        vc.toolbarItems = [share, .flexibleSpace(), label, .flexibleSpace(), del]
        nav = UINavigationController(rootViewController: vc)
        nav.setToolbarHidden(false, animated: false)
        if patchesBehind { nav.view.backgroundColor = .clear }
        super.init(frame: .zero)
        if let parent = (UIApplication.shared.delegate as? AppDelegate)?.window?.rootViewController {
            parent.addChild(nav); nav.view.frame = bounds; nav.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]; addSubview(nav.view); nav.didMove(toParent: parent)
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { self.dump() }
    }
    required init?(coder: NSCoder) { fatalError() }
    func dump() {
        nav.view.frame = bounds; nav.view.layoutIfNeeded()
        var out: [[String: Any]] = []
        collectTree(nav.view, 0, { $0.convert($0.bounds, to: nil).minY > 740 && $0.bounds.width > 0 }, &out)
        let tb = nav.toolbar.convert(nav.toolbar.bounds, to: nil)
        writeJSON(["toolbarFrame": [r(tb.minX), r(tb.minY), r(tb.width), r(tb.height)], "views": out], "toolbar-tree.json")
    }
}

func tabBarView(_ comp: String, _ p: [String: Any]) -> UIView? {
    switch comp {
    case "uikit-tabbar":
        ProbeTable.rows = (p["plain"] as? Bool ?? false) ? 0 : 60
        return TabBarHost(tabs: p["tabs"] as? Int ?? 3, selected: p["selected"] as? Int ?? 0, badge: p["badge"] as? Int ?? 0, search: p["search"] as? Bool ?? true,
                          minimize: p["minimize"] as? Bool ?? false, scroll: p["scroll"] as? Double)
    case "uikit-toolbar":
        ProbeTable.rows = (p["plain"] as? Bool ?? false) ? 0 : 60
        return ToolbarHost(title: p["title"] as? String ?? "12 items")
    default: return nil
    }
}

/// motion-tabbar: UITabBarController 선택 전환·스크롤 최소화 때 CALayer 애니메이션 기록(MotionLog 재사용). 구동기는 프로그램 전환이라 손가락 눌림·드래그 렌즈는 기록되지 않는다.
func runMotionTabBar(_ win: UIWindow) {
    let tbc = UITabBarController()
    let titles = ["Home", "Explore", "Alerts"]
    var tabs: [UITab] = titles.enumerated().map { i, t in
        let vc = ProbeTable(style: .plain); vc.title = t
        return UITab(title: t, image: UIImage(systemName: ["house", "magnifyingglass.circle", "bell"][i]), identifier: "t\(i)") { _ in vc }
    }
    tabs.append(UISearchTab { _ in let v = ProbeTable(style: .plain); v.title = "Search"; return v })
    tbc.tabs = tabs
    tbc.tabBarMinimizeBehavior = .onScrollDown
    win.rootViewController!.addChild(tbc); tbc.view.frame = win.bounds; win.rootViewController!.view.addSubview(tbc.view); tbc.didMove(toParent: win.rootViewController!)
    tbc.view.layoutIfNeeded()
    func step(_ i: Int, _ block: @escaping () -> Void) { DispatchQueue.main.asyncAfter(deadline: .now() + 1.0 + Double(i) * 1.8, execute: block) }
    func mark(_ n: String) { MotionLog.lines.append("{\"marker\":\"\(n)\",\"t\":\(r(CGFloat(CACurrentMediaTime() - MotionLog.t0)))}") }
    func table() -> ProbeTable? { tbc.selectedViewController as? ProbeTable }
    step(0) { mark("tab.select1"); tbc.selectedTab = tabs[1] }
    step(1) { mark("tab.select2"); tbc.selectedTab = tabs[2] }
    step(2) { mark("tab.select0"); tbc.selectedTab = tabs[0] }
    step(3) { mark("tab.search"); tbc.selectedTab = tabs[3] }
    step(4) { mark("tab.back0"); tbc.selectedTab = tabs[0] }
    step(5) { mark("minimize.scrollDown"); if let t = table() { t.tableView.setContentOffset(CGPoint(x: 0, y: 400), animated: true) } }
    step(6) { mark("minimize.scrollUp"); if let t = table() { t.tableView.setContentOffset(CGPoint(x: 0, y: -t.tableView.adjustedContentInset.top), animated: true) } }
    step(7) { MotionLog.flush("motion-tabbar.jsonl"); exit(0) }
}
