import UIKit

/// 라이브 UISlider 장면: 프레임마다 값·썸 뷰 트리 프레젠테이션 프레임을 slider-live.jsonl 로 기록.
final class SliderLive {
    var link: CADisplayLink?
    var lines: [String] = []
    let slider: UISlider
    var t0 = CACurrentMediaTime()
    init(_ s: UISlider) { slider = s }
    func walk(_ v: UIView, _ depth: Int, _ out: inout [[String: Any]]) {
        let p = v.layer.presentation() ?? v.layer
        let g = v.layer.presentation().map { slider.layer.convert($0.bounds, from: $0) } ?? v.convert(v.bounds, to: slider)
        out.append(["d": depth, "c": String(describing: type(of: v)), "f": [r(g.minX), r(g.minY), r(g.width), r(g.height)], "a": r(CGFloat(p.opacity))])
        v.subviews.forEach { walk($0, depth + 1, &out) }
    }
    @objc func tick() {
        var out: [[String: Any]] = []
        walk(slider, 0, &out)
        let o: [String: Any] = ["t": r(CGFloat(CACurrentMediaTime() - t0)), "v": r(CGFloat(slider.value)), "tracking": slider.isTracking, "tx": r(lastTouchX), "views": out]
        if let d = try? JSONSerialization.data(withJSONObject: o), let s = String(data: d, encoding: .utf8) { lines.append(s) }
        if lines.count % 5 == 0 { try? FileManager.default.createDirectory(atPath: outDir, withIntermediateDirectories: true); try? lines.joined(separator: "\n").write(toFile: outDir + "/slider-live.jsonl", atomically: true, encoding: .utf8) }
    }
}
var sliderLive: SliderLive?
var lastTouchX: CGFloat = -1

final class LoggedSlider: UISlider {
    override func beginTracking(_ t: UITouch, with e: UIEvent?) -> Bool { lastTouchX = t.location(in: self).x; return super.beginTracking(t, with: e) }
    override func continueTracking(_ t: UITouch, with e: UIEvent?) -> Bool { lastTouchX = t.location(in: self).x; return super.continueTracking(t, with: e) }
    override func endTracking(_ t: UITouch?, with e: UIEvent?) { lastTouchX = -1; super.endTracking(t, with: e) }
}

func runSliderLive(_ w: UIWindow) {
    let root = w.rootViewController!.view!
    if arg("-dark", "0") == "1" { w.overrideUserInterfaceStyle = .dark }
    root.backgroundColor = .systemBackground
    let y = CGFloat(Double(arg("-y", "200")) ?? 200)
    let s = LoggedSlider(frame: CGRect(x: 48, y: y, width: 306, height: 34))
    s.value = Float(arg("-value", "0.4")) ?? 0.4
    root.addSubview(s)
    let l = SliderLive(s); sliderLive = l
    let dl = CADisplayLink(target: l, selector: #selector(SliderLive.tick)); dl.add(to: .main, forMode: .common); l.link = dl
}

/// 스위치·분할 컨트롤 라이브 장면(-kind switch|seg): 눌림 영상 비교용으로 카탈로그 위치(pt)에 배치한다.
func runCtrlLive(_ w: UIWindow) {
    let root = w.rootViewController!.view!
    root.backgroundColor = .systemBackground
    if arg("-kind", "switch") == "seg" {
        let g = UISegmentedControl(items: ["One", "Two", "Three"])
        g.frame = CGRect(x: 48, y: 186, width: 306, height: 32)
        g.selectedSegmentIndex = 0
        root.addSubview(g)
    } else {
        let s = UISwitch(frame: CGRect(x: 291, y: 162, width: 63, height: 28))
        s.isOn = true
        root.addSubview(s)
    }
}
