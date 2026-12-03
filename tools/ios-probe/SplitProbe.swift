import UIKit

// W5.3 분할 뷰·사이드바·가장자리 스와이프 장면. makeView 의 default 분기에서 호출된다.
//
// uikit-splitview params: columns(2|3), mode(auto|beside|over|secondary), select(Int, 사이드바 선택 행), style(sidebar 행 수 rows)
//   -> UISplitViewController(style: .doubleColumn|.tripleColumn). 산출: splitview.json(열 프레임, 사이드바 행/선택 배경 프레임, 크기 클래스, displayMode)
// uikit-popmotion params: duration 샘플 길이(초) -> UINavigationController push 후 pop(animated) 을 CADisplayLink 로 샘플해 popmotion.json
//   (t, 위 페이지 x, 아래 페이지 x, 딤 알파). 장면 프레임은 윈도 좌표.

final class SplitSidebar: UICollectionViewController {
    let titles = ["Inbox", "Favorites", "Recents", "Shared", "Archive"]
    let icons = ["tray", "star", "clock", "person.2", "archivebox"]
    init() {
        var cfg = UICollectionLayoutListConfiguration(appearance: .sidebar)
        cfg.headerMode = .none
        super.init(collectionViewLayout: UICollectionViewCompositionalLayout.list(using: cfg))
    }
    required init?(coder: NSCoder) { fatalError() }
    override func collectionView(_ c: UICollectionView, numberOfItemsInSection s: Int) -> Int { titles.count }
    override func viewDidLoad() {
        super.viewDidLoad()
        collectionView.register(UICollectionViewListCell.self, forCellWithReuseIdentifier: "c")
    }
    override func collectionView(_ c: UICollectionView, cellForItemAt i: IndexPath) -> UICollectionViewCell {
        let cell = c.dequeueReusableCell(withReuseIdentifier: "c", for: i) as! UICollectionViewListCell
        var cf = cell.defaultContentConfiguration(); cf.text = titles[i.item]; cf.image = UIImage(systemName: icons[i.item]); cell.contentConfiguration = cf
        return cell
    }
}

func splitDump(_ v: UIView, _ out: inout [[String: Any]], _ depth: Int = 0) {
    let g = v.convert(v.bounds, to: nil)
    let n = String(describing: type(of: v))
    if depth <= 7, n.contains("Selection") || n.contains("ListCell") || n.contains("Sidebar") || n.contains("Glass") || n.contains("Visual") {
        out.append(["d": depth, "cls": n, "frame": [r(g.minX), r(g.minY), r(g.width), r(g.height)], "alpha": r(v.alpha), "radius": r(v.layer.cornerRadius)])
    }
    for s in v.subviews { splitDump(s, &out, depth + 1) }
}

final class SplitHost: UIView {
    let split: UISplitViewController
    let selectRow: Int
    init(columns: Int, mode: String, select: Int) {
        selectRow = select
        split = UISplitViewController(style: columns == 3 ? .tripleColumn : .doubleColumn)
        super.init(frame: .zero)
        let side = SplitSidebar()
        side.title = "Library"
        let mid = UIViewController(); mid.view.backgroundColor = .systemBackground; mid.title = "Content"
        let detail = UIViewController(); detail.view.backgroundColor = .systemBackground; detail.title = "Detail"
        split.setViewController(UINavigationController(rootViewController: side), for: .primary)
        if columns == 3 { split.setViewController(UINavigationController(rootViewController: mid), for: .supplementary) }
        split.setViewController(UINavigationController(rootViewController: detail), for: .secondary)
        let compactSide = SplitSidebar(); compactSide.title = "Library"
        split.setViewController(UINavigationController(rootViewController: compactSide), for: .compact)
        switch mode {
        case "beside": split.preferredDisplayMode = .oneBesideSecondary
        case "over": split.preferredDisplayMode = .oneOverSecondary
        case "secondary": split.preferredDisplayMode = .secondaryOnly
        default: split.preferredDisplayMode = .automatic
        }
        if let parent = (UIApplication.shared.delegate as? AppDelegate)?.window?.rootViewController {
            parent.addChild(split); split.view.frame = bounds; split.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]
            addSubview(split.view); split.didMove(toParent: parent)
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { self.run() }
    }
    required init?(coder: NSCoder) { fatalError() }
    func f(_ v: UIView?) -> [Double] {
        guard let v = v else { return [] }
        let g = v.convert(v.bounds, to: nil); return [r(g.minX), r(g.minY), r(g.width), r(g.height)]
    }
    func run() {
        split.view.frame = bounds; split.view.layoutIfNeeded()
        let side = (split.viewController(for: .primary) as? UINavigationController)?.viewControllers.first as? SplitSidebar
        side?.collectionView.selectItem(at: IndexPath(item: selectRow, section: 0), animated: false, scrollPosition: [])
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.5) {
            var tree: [[String: Any]] = []
            splitDump(self.split.view, &tree)
            side?.collectionView.layoutIfNeeded()
            let cells = side?.collectionView.visibleCells.map { self.f($0) } ?? []
            writeJSON([
                "hSizeClass": self.split.traitCollection.horizontalSizeClass.rawValue, "vSizeClass": self.split.traitCollection.verticalSizeClass.rawValue,
                "displayMode": self.split.displayMode.rawValue, "isCollapsed": self.split.isCollapsed, "style": self.split.style.rawValue,
                "split": self.f(self.split.view),
                "primary": self.f(self.split.viewController(for: .primary)?.view), "supplementary": self.f(self.split.viewController(for: .supplementary)?.view),
                "secondary": self.f(self.split.viewController(for: .secondary)?.view),
                "primaryWidth": r(self.split.primaryColumnWidth), "supplementaryWidth": self.split.style == .tripleColumn ? r(self.split.supplementaryColumnWidth) : 0,
                "cells": cells, "tree": tree,
            ], "splitview.json")
        }
    }
}

final class PopHost: UIView {
    let nav: UINavigationController
    var link: CADisplayLink?
    var samples: [[String: Any]] = []
    var t0 = CACurrentMediaTime()
    let under = UIViewController(), top = UIViewController()
    init() {
        under.view.backgroundColor = .systemGreen; under.title = "Under"
        top.view.backgroundColor = .systemBackground; top.title = "Top"
        nav = UINavigationController(rootViewController: under)
        super.init(frame: .zero)
        nav.pushViewController(top, animated: false)
        if let parent = (UIApplication.shared.delegate as? AppDelegate)?.window?.rootViewController {
            parent.addChild(nav); nav.view.frame = bounds; nav.view.autoresizingMask = [.flexibleWidth, .flexibleHeight]; addSubview(nav.view); nav.didMove(toParent: parent)
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { self.start() }
    }
    required init?(coder: NSCoder) { fatalError() }
    func dim(_ v: UIView, _ out: inout [Double]) {
        if String(describing: type(of: v)).contains("Dimming") { var a: CGFloat = -1; v.backgroundColor?.getWhite(nil, alpha: &a); out.append(r(a)); out.append(r(CGFloat(v.layer.presentation()?.opacity ?? Float(v.alpha)))) }
        for s in v.subviews { dim(s, &out) }
    }
    func start() {
        nav.view.frame = bounds; nav.view.layoutIfNeeded()
        t0 = CACurrentMediaTime()
        nav.popViewController(animated: true)
        link = CADisplayLink(target: self, selector: #selector(tick)); link?.add(to: .main, forMode: .common)
        DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
            self.link?.invalidate()
            writeJSON(["width": r(self.bounds.width), "samples": self.samples], "popmotion.json")
        }
    }
    @objc func tick() {
        func x(_ vc: UIViewController) -> Double {
            guard let l = vc.view.layer.presentation() else { return -1 }
            return r(l.convert(CGPoint.zero, to: nil).x)
        }
        var d: [Double] = []; dim(nav.view, &d)
        samples.append(["t": r(CGFloat(CACurrentMediaTime() - t0)), "topX": x(top), "underX": x(under), "dim": d])
    }
}

func splitProbeView(_ comp: String, _ p: [String: Any]) -> UIView? {
    switch comp {
    case "uikit-splitview": return SplitHost(columns: p["columns"] as? Int ?? 2, mode: p["mode"] as? String ?? "auto", select: p["select"] as? Int ?? 0)
    case "uikit-popmotion": return PopHost()
    default: return nil
    }
}
