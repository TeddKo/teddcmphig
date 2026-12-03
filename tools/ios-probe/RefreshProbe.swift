import UIKit

// W5.4 당겨서 새로고침 장면: UITableView + UIRefreshControl.
//
// uikit-refresh params: rows(Int, 기본 20), pull(Double, 상단 너머로 당긴 pt: contentOffset 을 프로그램으로 설정), refreshing(Bool, beginRefreshing),
//   log(Bool, 실제 드래그/해제/새로고침 시작 이벤트를 -out/refresh.jsonl 에 기록), sweep(Bool, pull 0..120 을 6pt 씩 올리며 -out/refresh.sweep.json 에 스포크 계층 기록),
//   release(Bool, log 와 함께: 해제 후 2s 뒤 endRefreshing), autoEnd(Double, refreshing 시작 후 이 초 뒤 endRefreshing 하며 CA 애니메이션 기록)

func refreshLayerTree(_ l: CALayer, _ depth: Int = 0) -> [[String: Any]] {
    var out: [[String: Any]] = [[
        "d": depth, "cls": String(describing: type(of: l)), "frame": [r(l.frame.minX), r(l.frame.minY), r(l.frame.width), r(l.frame.height)],
        "opacity": r(CGFloat(l.opacity)), "hidden": l.isHidden, "delegate": l.delegate.map { String(describing: type(of: $0)) } ?? "",
        "tf": [r(l.transform.m11), r(l.transform.m12), r(l.transform.m21), r(l.transform.m22)],
    ]]
    let t = (l.presentation() ?? l).transform
    out[out.count - 1]["m"] = [r(t.m11), r(t.m12), r(t.m21), r(t.m22), r(t.m41), r(t.m42)]
    out[out.count - 1]["presOpacity"] = r(CGFloat((l.presentation() ?? l).opacity))
    out[out.count - 1]["bounds"] = [r(l.bounds.width), r(l.bounds.height)]
    out[out.count - 1]["cornerRadius"] = r(l.cornerRadius)
    out[out.count - 1]["anchor"] = [r(l.anchorPoint.x), r(l.anchorPoint.y)]
    if let rep = l as? CAReplicatorLayer {
        let it = rep.instanceTransform
        out[out.count - 1]["rep"] = ["count": rep.instanceCount, "delay": rep.instanceDelay, "alphaOffset": r(CGFloat(rep.instanceAlphaOffset)), "tf": [r(it.m11), r(it.m12), r(it.m21), r(it.m22), r(it.m41), r(it.m42)]]
    }
    out[out.count - 1]["anims"] = (l.animationKeys() ?? [])
    for s in l.sublayers ?? [] { out += refreshLayerTree(s, depth + 1) }
    return out
}

func findReplicator(_ l: CALayer) -> CAReplicatorLayer? {
    if let r = l as? CAReplicatorLayer { return r }
    for c in l.sublayers ?? [] { if let r = findReplicator(c) { return r } }
    return nil
}
func animDump(_ l: CALayer, _ out: inout [[String: Any]]) {
    for k in l.animationKeys() ?? [] {
        guard let a = l.animation(forKey: k) else { continue }
        var d: [String: Any] = ["layer": String(describing: type(of: l)), "key": k, "class": String(describing: type(of: a)), "duration": a.duration, "repeat": a.repeatCount, "speed": a.speed, "timeOffset": a.timeOffset, "autoreverses": a.autoreverses]
        if let kf = a as? CAKeyframeAnimation { d["calculationMode"] = kf.calculationMode.rawValue; d["keyTimes"] = kf.keyTimes?.map { $0.doubleValue } ?? [] }
        out.append(d)
    }
    for c in l.sublayers ?? [] { animDump(c, &out) }
}

final class RefreshHost: UIView, UITableViewDataSource, UITableViewDelegate {
    let tv = UITableView(frame: .zero, style: .insetGrouped)
    let rc = UIRefreshControl()
    var rows = 20
    var logging = false
    var releaseEnd = false
    var autoEnd = 0.0
    var events: [String] = []
    var shotNext = 20.0
    var shots = false
    var shotPulls: [Double] = []
    var shotPullsDone = 0
    var lastY = Double.nan
    var dlOn = false
    var t0 = CACurrentMediaTime()
    init(rows: Int, pull: Double, refreshing: Bool, log: Bool, sweep: Bool, release: Bool, autoEnd: Double, shots: Bool = false, snapPulls: [Double] = [], shotPulls: [Double] = []) {
        self.shotPulls = shotPulls
        super.init(frame: .zero)
        self.shots = shots
        self.rows = rows; logging = log; releaseEnd = release; self.autoEnd = autoEnd
        tv.dataSource = self; tv.delegate = self
        if log { let dl = CADisplayLink(target: self, selector: #selector(tick)); dl.add(to: .main, forMode: .common) }
        tv.refreshControl = rc
        rc.addTarget(self, action: #selector(fired), for: .valueChanged)
        tv.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        addSubview(tv)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) { [self] in
            tv.layoutIfNeeded()
            if refreshing { rc.beginRefreshing(); tv.setContentOffset(CGPoint(x: 0, y: -tv.adjustedContentInset.top - rc.frame.height), animated: false) }
            else if pull > 0 { tv.setContentOffset(CGPoint(x: 0, y: -tv.adjustedContentInset.top - pull), animated: false) }
            if sweep { runSweep() }
            if !snapPulls.isEmpty { runSnaps(snapPulls) }
            if autoEnd > 0 {
                DispatchQueue.main.asyncAfter(deadline: .now() + autoEnd) { [self] in
                    rec("endRefreshing.call"); rc.endRefreshing()
                    DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { MotionLog.flush("refresh.motion.jsonl"); self.flushEvents() }
                }
            }
        }
    }
    required init?(coder: NSCoder) { fatalError() }
    override func layoutSubviews() { super.layoutSubviews(); tv.frame = bounds }
    func rec(_ ev: String, _ extra: [String: Any] = [:]) {
        var d: [String: Any] = ["t": r(CGFloat(CACurrentMediaTime() - t0)), "ev": ev, "tr": r(tv.panGestureRecognizer.translation(in: nil).y), "offsetY": r(tv.contentOffset.y), "top": r(tv.adjustedContentInset.top),
                                "inset": r(tv.contentInset.top), "rcH": r(rc.frame.height), "refreshing": rc.isRefreshing, "dragging": tv.isDragging, "decel": tv.isDecelerating]
        if let rep = findReplicator(rc.layer) {
            let p = (rep.presentation() ?? rep)
            d["repOpacity"] = r(CGFloat(p.opacity)); d["repAlphaOffset"] = r(CGFloat(p.instanceAlphaOffset))
            d["repModelAlphaOffset"] = r(CGFloat(rep.instanceAlphaOffset)); d["repModelOpacity"] = r(CGFloat(rep.opacity))
            if let ic = rep.instanceColor, let comps = ic.components { d["repInstanceColor"] = comps.map { Double($0) } }
            d["repRedOff"] = Double(rep.instanceRedOffset); d["repGreenOff"] = Double(rep.instanceGreenOffset); d["repBlueOff"] = Double(rep.instanceBlueOffset)
            let q = rep.presentation()
            if let ic = q?.instanceColor, let comps = ic.components { d["repPresInstanceColor"] = comps.map { Double($0) } }
        }
        for (k, v) in extra { d[k] = v }
        if let data = try? JSONSerialization.data(withJSONObject: d, options: [.sortedKeys]), let s = String(data: data, encoding: .utf8) { events.append(s) }
    }
    func flushEvents() {
        try? FileManager.default.createDirectory(atPath: outDir, withIntermediateDirectories: true)
        try? (events.joined(separator: "\n") + "\n").write(toFile: outDir + "/refresh.jsonl", atomically: true, encoding: .utf8)
    }
    @objc func fired() {
        var ad: [[String: Any]] = []; animDump(rc.layer, &ad)
        rec("valueChanged", ["anims": ad]); flushEvents()
        if shots { for (i, d) in [0.05, 0.3, 0.6, 1.0, 1.5, 2.0, 2.5, 3.0].enumerated() { DispatchQueue.main.asyncAfter(deadline: .now() + d) { [self] in snap("refreshing\(i)"); rec("refreshingShot\(i)") } } }
        if releaseEnd { DispatchQueue.main.asyncAfter(deadline: .now() + 4) { [self] in rec("endRefreshing.call"); rc.endRefreshing(); DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) { self.flushEvents(); MotionLog.flush("refresh.motion.jsonl") } } }
    }
    @objc func tick() {
        let y = Double(tv.contentOffset.y)
        if y != lastY { lastY = y; if !tv.isDragging { rec("frame") } }
    }
    func snap(_ name: String) {
        guard let w = window else { return }
        let img = UIGraphicsImageRenderer(bounds: w.bounds, format: { let f = UIGraphicsImageRendererFormat(); f.scale = 3; f.preferredRange = .standard; f.opaque = true; return f }()).image { _ in w.drawHierarchy(in: w.bounds, afterScreenUpdates: false) }
        try? FileManager.default.createDirectory(atPath: outDir, withIntermediateDirectories: true)
        try? img.pngData()?.write(to: URL(fileURLWithPath: outDir + "/" + name + ".png"))
    }
    func scrollViewDidScroll(_ s: UIScrollView) {
        if logging { rec("scroll") }
        let pull = -(s.contentOffset.y + s.adjustedContentInset.top)
        if shots && s.isDragging && shotPullsDone < shotPulls.count && Double(pull) >= shotPulls[shotPullsDone] {
            snap("drag-t\(shotPullsDone)"); rec("snapAt", ["pull": Double(pull), "target": shotPulls[shotPullsDone]]); shotPullsDone += 1
        }
        if shots && s.isDragging && pull >= shotNext { snap("drag-pull\(Int(shotNext))"); shotNext += 20 }
    }
    func scrollViewWillBeginDragging(_ s: UIScrollView) { if logging { rec("willBeginDragging") } }
    func scrollViewWillEndDragging(_ s: UIScrollView, withVelocity v: CGPoint, targetContentOffset t: UnsafeMutablePointer<CGPoint>) { if logging { rec("willEndDragging", ["vy": r(v.y), "target": r(t.pointee.y)]); flushEvents() } }
    func scrollViewDidEndDragging(_ s: UIScrollView, willDecelerate d: Bool) { if logging { rec("didEndDragging", ["willDecelerate": d]) } }
    func scrollViewDidEndDecelerating(_ s: UIScrollView) { if logging { rec("didEndDecelerating"); flushEvents() } }
    func runSnaps(_ pulls: [Double]) {
        var i = 0
        func next() {
            guard i < pulls.count else { return }
            let p = pulls[i]
            tv.setContentOffset(CGPoint(x: 0, y: -tv.adjustedContentInset.top - p), animated: false)
            tv.layoutIfNeeded()
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { [self] in
                snap("snap-pull\(Int(p))"); rec("snap", ["pull": p]); flushEvents(); i += 1; next()
            }
        }
        next()
    }
    func runSweep() {
        var frames: [[String: Any]] = []
        var pull = 0.0
        func next() {
            tv.setContentOffset(CGPoint(x: 0, y: -tv.adjustedContentInset.top - pull), animated: false)
            tv.layoutIfNeeded()
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.12) { [self] in
                frames.append(["pull": pull, "rcFrame": [r(rc.frame.minX), r(rc.frame.minY), r(rc.frame.width), r(rc.frame.height)], "rcAlpha": r(rc.alpha),
                               "views": viewTree(rc), "layers": refreshLayerTree(rc.layer)])
                pull += 6
                if pull <= 120 { next() } else { writeJSON(["top": r(tv.adjustedContentInset.top), "frames": frames], "refresh.sweep.json") }
            }
        }
        next()
    }
    func numberOfSections(in t: UITableView) -> Int { 1 }
    func tableView(_ t: UITableView, numberOfRowsInSection s: Int) -> Int { rows }
    func tableView(_ t: UITableView, cellForRowAt i: IndexPath) -> UITableViewCell {
        let c = UITableViewCell(style: .default, reuseIdentifier: nil)
        var cf = c.defaultContentConfiguration(); cf.text = "Row \(i.row)"; c.contentConfiguration = cf; return c
    }
}

func refreshView(_ comp: String, _ p: [String: Any]) -> UIView? {
    guard comp == "uikit-refresh" else { return nil }
    if p["autoEnd"] != nil || p["log"] as? Bool == true { installSwizzle() }
    return RefreshHost(rows: p["rows"] as? Int ?? 20, pull: p["pull"] as? Double ?? 0, refreshing: p["refreshing"] as? Bool ?? false, log: p["log"] as? Bool ?? false,
                       sweep: p["sweep"] as? Bool ?? false, release: p["release"] as? Bool ?? false, autoEnd: p["autoEnd"] as? Double ?? 0, shots: p["shots"] as? Bool ?? false, snapPulls: p["snapPulls"] as? [Double] ?? [], shotPulls: p["shotPulls"] as? [Double] ?? [])
}
