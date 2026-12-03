import UIKit
import SwiftUI

/// W4.7 프레젠테이션(Alert/ConfirmationDialog/Popover) 프로브: SwiftUI `.alert/.confirmationDialog/.popover` 를 장면에서 자동 표시하고
/// 1.5초 뒤 모든 윈도 뷰 트리를 presented-tree.json 으로 덤프한다. 스크린샷은 시뮬레이터에서 `simctl io screenshot`.
struct PresentationProbe: View {
    let kind: String; let title: String; let message: String; let buttons: [[String: String]]; let content: String; let edge: String
    @State private var shown = false
    var body: some View {
        ZStack {
            Color.clear
            if kind == "popover" {
                Button("Anchor") {}.buttonStyle(.borderedProminent)
                    .popover(isPresented: $shown, attachmentAnchor: .point(.center), arrowEdge: edge == "bottom" ? .bottom : edge == "leading" ? .leading : edge == "trailing" ? .trailing : .top) {
                        Text(content).padding().presentationCompactAdaptation(.popover)
                    }
            }
        }
        .modifier(PresentModifier(kind: kind, shown: $shown, title: title, message: message, buttons: buttons))
        .onAppear { DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { shown = true } }
    }
}
struct PresentModifier: ViewModifier {
    let kind: String; @Binding var shown: Bool; let title: String; let message: String; let buttons: [[String: String]]
    @ViewBuilder func actions() -> some View {
        ForEach(Array(buttons.enumerated()), id: \.offset) { _, b in
            Button(b["title"] ?? "OK", role: b["role"] == "cancel" ? .cancel : b["role"] == "destructive" ? .destructive : nil) {}
        }
    }
    func body(content: Content) -> some View {
        switch kind {
        case "alert": content.alert(title, isPresented: $shown) { actions() } message: { if !message.isEmpty { Text(message) } }
        case "confirmation": content.confirmationDialog(title, isPresented: $shown, titleVisibility: title.isEmpty ? .hidden : .visible) { actions() } message: { if !message.isEmpty { Text(message) } }
        default: content
        }
    }
}
func presentationView(_ comp: String, _ p: [String: Any]) -> UIView? {
    guard comp == "swiftui-alert" || comp == "swiftui-confirmation" || comp == "swiftui-popover" else { return nil }
    let kind = comp.replacingOccurrences(of: "swiftui-", with: "")
    let v = PresentationProbe(kind: kind, title: p["title"] as? String ?? "", message: p["message"] as? String ?? "",
                              buttons: p["buttons"] as? [[String: String]] ?? [["title": "Cancel", "role": "cancel"], ["title": "OK"]],
                              content: p["content"] as? String ?? "Popover content", edge: p["edge"] as? String ?? "top")
    let h = UIHostingController(rootView: v); h.view.backgroundColor = .clear; hosts.append(h)
    DispatchQueue.main.asyncAfter(deadline: .now() + 1.8) {
        var all: [[String: Any]] = []
        for sc in UIApplication.shared.connectedScenes { for w in (sc as? UIWindowScene)?.windows ?? [] { all += viewTree(w) } }
        writeJSON(["views": all], "presented-tree.json")
    }
    return h.view
}

/// `-mode motion-presentation`: UIAlertController(alert/actionSheet) 표시·해제와 SwiftUI 팝오버 표시·해제 시 CA 애니메이션을 motion-presentation.jsonl 로 기록.
func runPresentationMotion(_ win: UIWindow) {
    let vc = win.rootViewController!
    vc.view.backgroundColor = .systemGroupedBackground
    func mark(_ n: String) { MotionLog.lines.append("{\"marker\":\"\(n)\",\"t\":\(r(CGFloat(CACurrentMediaTime() - MotionLog.t0)))}") }
    func step(_ i: Int, _ block: @escaping () -> Void) { DispatchQueue.main.asyncAfter(deadline: .now() + 1.0 + Double(i) * 2.0, execute: block) }
    let alert = UIAlertController(title: "Save changes?", message: "Your edits will be lost if you do not save them.", preferredStyle: .alert)
    alert.addAction(UIAlertAction(title: "Cancel", style: .cancel)); alert.addAction(UIAlertAction(title: "Save", style: .default))
    step(0) { mark("alert.present"); vc.present(alert, animated: true) }
    step(1) { mark("alert.dismiss"); alert.dismiss(animated: true) }
    let host = UIHostingController(rootView: PresentationProbe(kind: "popover", title: "", message: "", buttons: [], content: "The arrow points to the anchor.", edge: "top"))
    step(2) { mark("popover.present"); vc.addChild(host); host.view.frame = vc.view.bounds; host.view.backgroundColor = .clear; vc.view.addSubview(host.view); host.didMove(toParent: vc) }
    step(3) { mark("popover.dismiss"); (vc.presentedViewController)?.dismiss(animated: true) }
    step(5) { MotionLog.flush("motion-presentation.jsonl"); exit(0) }
}
