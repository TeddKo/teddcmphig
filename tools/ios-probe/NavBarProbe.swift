import UIKit

// W5.1 내비게이션 바 장면: UINavigationController 큰 제목 + 스크롤 오프셋. makeView 의 default 분기에서 호출된다.
//
// uikit-navbar params: title(String), offset(Double, pt; 양수 = 위로 스크롤한 양, 음수 = 아래로 당김(바운스)),
//   back(Bool, 뒤로 버튼), trailing(Bool, 우측 + 버튼), sweep([Double], 지정 시 오프셋을 순서대로 적용하며 큰/작은 제목의 알파·프레임을 navbar-sweep.json 에 기록)
// 장면 프레임은 윈도 좌표, 상태바 62pt 는 시뮬레이터 실제값.

final class NavBarTable: UITableViewController {
    override func viewDidLoad() { super.viewDidLoad(); if patchesBehind { tableView.backgroundColor = .clear } }
    override func numberOfSections(in t: UITableView) -> Int { 1 }
    override func tableView(_ t: UITableView, numberOfRowsInSection s: Int) -> Int { 40 }
    override func tableView(_ t: UITableView, cellForRowAt i: IndexPath) -> UITableViewCell {
        let c = UITableViewCell(style: .default, reuseIdentifier: nil)
        var cf = c.defaultContentConfiguration(); cf.text = "Row \(i.row)"; c.contentConfiguration = cf
        return c
    }
}

func navLabels(_ v: UIView, _ title: String, _ out: inout [[String: Any]]) {
    if let l = v as? UILabel, l.text == title {
        let g = l.convert(l.bounds, to: nil)
        var a: CGFloat = 1; var cur: UIView? = l
        while let c = cur { a *= c.alpha; if c.isHidden { a = 0 }; cur = c.superview }
        out.append(["cls": String(describing: type(of: l)), "frame": [r(g.minX), r(g.minY), r(g.width), r(g.height)], "alpha": r(a), "scaleX": r(l.bounds.width > 0 ? g.width / l.bounds.width : 0), "font": r(l.font.pointSize)])
    }
    for s in v.subviews { navLabels(s, title, &out) }
}

final class NavBarHost: UIView {
    let nav: UINavigationController
    let table = NavBarTable(style: .plain)
    let title: String
    let offset: CGFloat
    let sweep: [Double]
    init(title: String, offset: CGFloat, back: Bool, trailing: Bool, sweep: [Double]) {
        self.title = title; self.offset = offset; self.sweep = sweep
        let root = UIViewController(); root.title = "Back"; root.view.backgroundColor = .systemBackground
        nav = UINavigationController(rootViewController: root)
        nav.navigationBar.prefersLargeTitles = true
        if patchesBehind { nav.view.backgroundColor = .clear; root.view.backgroundColor = .clear }
        super.init(frame: .zero)
        table.title = title
        table.navigationItem.largeTitleDisplayMode = .always
        if trailing { table.navigationItem.rightBarButtonItem = UIBarButtonItem(image: UIImage(systemName: "plus"), style: .plain, target: nil, action: nil) }
        if back { nav.pushViewController(table, animated: false) } else { nav.setViewControllers([table], animated: false) }
        if let parent = (UIApplication.shared.delegate as? AppDelegate)?.window?.rootViewController {
            parent.addChild(nav); nav.view.frame = bounds; nav.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]; addSubview(nav.view); nav.didMove(toParent: parent)
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { self.run() }
    }
    required init?(coder: NSCoder) { fatalError() }
    func setOffset(_ o: CGFloat) {
        table.tableView.contentOffset = CGPoint(x: 0, y: -table.tableView.adjustedContentInset.top + o)
    }
    func sample() -> [String: Any] {
        var labels: [[String: Any]] = []
        navLabels(nav.navigationBar, title, &labels)
        let nb = nav.navigationBar.convert(nav.navigationBar.bounds, to: nil)
        return ["barFrame": [r(nb.minX), r(nb.minY), r(nb.width), r(nb.height)], "inset": r(table.tableView.adjustedContentInset.top), "offsetY": r(table.tableView.contentOffset.y), "labels": labels]
    }
    func run() {
        nav.view.frame = bounds; nav.view.layoutIfNeeded()
        if sweep.isEmpty { setOffset(offset); return }
        var rows: [[String: Any]] = []
        func step(_ i: Int) {
            if i >= sweep.count { writeJSON(["title": title, "steps": rows], "navbar-sweep.json"); return }
            setOffset(CGFloat(sweep[i]))
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) {
                var s = self.sample(); s["offset"] = self.sweep[i]; rows.append(s); step(i + 1)
            }
        }
        step(0)
    }
}

func navBarView(_ comp: String, _ p: [String: Any]) -> UIView? {
    guard comp == "uikit-navbar" else { return nil }
    return NavBarHost(title: p["title"] as? String ?? "Photos", offset: CGFloat(p["offset"] as? Double ?? 0), back: p["back"] as? Bool ?? true,
                      trailing: p["trailing"] as? Bool ?? true, sweep: p["sweep"] as? [Double] ?? [])
}
