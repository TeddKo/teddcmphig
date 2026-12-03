import SwiftUI
import UIKit

// W4 목록 장면: SwiftUI `List`(insetGrouped/plain/grouped) 와 UIKit 목록 셀 눌림. makeView 의 default 분기에서 호출된다.
//
// swiftui-list params: style(insetGrouped|plain|grouped), sections:[{header?, footer?, rows:[{kind: text|value|toggle|check|chevron|icon, title, value?, on?}]}]
// uikit-list params: rows(Int), highlight(Int, 눌림 상태로 둘 행 인덱스, -1 없음), swipe(Bool, 마지막 행 trailing 액션 구성)

struct ListProbeRow: View {
    let r: [String: Any]
    var body: some View {
        let t = r["title"] as? String ?? "Row"
        switch r["kind"] as? String ?? "text" {
        case "value": LabeledContent(t, value: r["value"] as? String ?? "Value")
        case "toggle": Toggle(t, isOn: .constant(r["on"] as? Bool ?? true))
        case "check": HStack { Text(t); Spacer(); Image(systemName: "checkmark").fontWeight(.semibold).foregroundStyle(.tint) }
        case "chevron": HStack { Text(t); Spacer(); Image(systemName: "chevron.forward").font(.footnote.weight(.semibold)).foregroundStyle(.tertiary) }
        case "icon":
            Label {
                Text(t)
            } icon: {
                Image(systemName: "star.fill").foregroundStyle(.white).frame(width: 29, height: 29)
                    .background(.orange, in: RoundedRectangle(cornerRadius: 6.5, style: .continuous))
            }
        default: Text(t)
        }
    }
}

struct ListProbeView: View {
    let style: String
    let sections: [[String: Any]]
    var body: some View {
        let l = List {
            ForEach(Array(sections.enumerated()), id: \.offset) { _, sec in
                let rows = Array((sec["rows"] as? [[String: Any]] ?? []).enumerated())
                let h = sec["header"] as? String
                let f = sec["footer"] as? String
                if let h = h, let f = f {
                    Section(header: Text(h), footer: Text(f)) { ForEach(rows, id: \.offset) { _, r in ListProbeRow(r: r) } }
                } else if let h = h {
                    Section(header: Text(h)) { ForEach(rows, id: \.offset) { _, r in ListProbeRow(r: r) } }
                } else if let f = f {
                    Section(footer: Text(f)) { ForEach(rows, id: \.offset) { _, r in ListProbeRow(r: r) } }
                } else {
                    Section { ForEach(rows, id: \.offset) { _, r in ListProbeRow(r: r) } }
                }
            }
        }
        switch style {
        case "plain": l.listStyle(.plain)
        case "grouped": l.listStyle(.grouped)
        default: l.listStyle(.insetGrouped)
        }
    }
}

final class UIKitListHost: UIView, UICollectionViewDataSource {
    var cv: UICollectionView!
    var count = 3
    var highlight = -1
    var swipe = false
    var reg: UICollectionView.CellRegistration<UICollectionViewListCell, Int>!
    init(count: Int, highlight: Int, swipe: Bool) {
        super.init(frame: .zero)
        self.count = count; self.highlight = highlight; self.swipe = swipe
        var lc = UICollectionLayoutListConfiguration(appearance: .insetGrouped)
        lc.headerMode = .none
        if swipe {
            lc.trailingSwipeActionsConfigurationProvider = { _ in
                UISwipeActionsConfiguration(actions: [UIContextualAction(style: .destructive, title: "Delete") { _, _, done in done(true) }])
            }
        }
        cv = UICollectionView(frame: .zero, collectionViewLayout: UICollectionViewCompositionalLayout.list(using: lc))
        cv.dataSource = self
        cv.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        addSubview(cv)
        reg = UICollectionView.CellRegistration<UICollectionViewListCell, Int> { cell, _, i in
            var cf = cell.defaultContentConfiguration(); cf.text = "Row \(i)"; cell.contentConfiguration = cf
        }
    }
    required init?(coder: NSCoder) { fatalError() }
    override func layoutSubviews() {
        super.layoutSubviews()
        cv.frame = bounds
        cv.layoutIfNeeded()
        if highlight >= 0, let cell = cv.cellForItem(at: IndexPath(item: highlight, section: 0)) { cell.isHighlighted = true }
    }
    func collectionView(_ c: UICollectionView, numberOfItemsInSection s: Int) -> Int { count }
    func collectionView(_ c: UICollectionView, cellForItemAt i: IndexPath) -> UICollectionViewCell { c.dequeueConfiguredReusableCell(using: reg, for: i, item: i.item) }
}

func listView(_ comp: String, _ p: [String: Any]) -> UIView? {
    switch comp {
    case "swiftui-list":
        let h = UIHostingController(rootView: ListProbeView(style: p["style"] as? String ?? "insetGrouped", sections: p["sections"] as? [[String: Any]] ?? []))
        h.view.backgroundColor = .clear; hosts.append(h); return h.view
    case "uikit-list":
        return UIKitListHost(count: p["rows"] as? Int ?? 3, highlight: p["highlight"] as? Int ?? -1, swipe: p["swipe"] as? Bool ?? false)
    default: return refreshView(comp, p)
    }
}
