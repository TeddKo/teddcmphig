package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.node.DelegatableNode
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.source.HideableLayer

/**
 * 렌더러가 읽는 소스 입력. 같은 효과 체인에 입력만 교체된다.
 * [g] 는 이 입력 소스 층 좌표계의 글래스 좌상단이며 입력마다 다르다.
 */
internal sealed class SourceInput {
    var g: Offset = Offset.Zero

    /** 소스 층 직접 참조(33+/iOS 비멤버). 층별 추가 변환은 소스 층 중심 기준이고 노드가 프레임마다 갱신한다. */
    class Live(val source: GlassSource) : SourceInput() {
        var translationX = 0f
        var translationY = 0f
        var scaleX = 1f
        var scaleY = 1f
        var rotationZ = 0f
        var alpha = 1f

        /** 읽는 글래스가 이 소스의 멤버인지. 멤버는 기록 중인 소스의 직전 확정 내용을 읽으므로 렌더러가 한 번 더 기록한다. */
        var member = false
    }

    /**
     * 스냅샷 비트맵. [origin] 은 소스 층 좌표의 좌상단, [scale] 은 소스 1px 당 비트맵 px.
     * [press] 는 Press 변형 여부이며 R-Snapshot 이 Rest·Press 를 구분하는 데만 쓴다.
     */
    class Snapshot(val bitmap: ImageBitmap, val origin: Offset, val scale: Float, val press: Boolean = false) : SourceInput() {
        /** R-Shader 가 Rest 위에 Press 를 π 알파로 덮어 전환할 때 쓰는 그리기 알파. */
        var alpha = 1f
    }
}

/** F14 변환: 글래스 로컬 피벗 기준 배율. 노드가 프레임마다 값을 갱신하는 재사용 객체. */
internal class Transform14 {
    var scaleX = 1f
    var scaleY = 1f
    var pivot = Offset.Zero
}

/** 글래스 본체 렌더러. 플랫폼 능력별 구현(R-Shader, R-Snapshot)이 노드 attach 때 하나 선택된다. */
@OptIn(ExperimentalGlassApi::class)
internal interface GlassBodyRenderer {
    /** 소스 층을 직접 참조할 수 있는 렌더러(R-Shader)인지. 읽는 글래스 단위 Live 판정에 쓰인다. */
    val liveLayerReference: Boolean

    /** 멤버·비멤버 구분 없이 모든 소스를 층 입력으로 읽고 멤버 숨김까지 렌더러가 맡는지(GL 경로). */
    val readsEverySourceLive: Boolean get() = false

    /** 렌더러가 내용 확정을 기다리다 다시 그려야 할 때 부르는 훅을 노드가 연결한다. */
    fun attachRedraw(redraw: () -> Unit) {}

    /** 호스트 창이 그려질 때마다 [onDraw] 를 부르도록 렌더러가 구독해야 할 때(스냅샷 경로의 낮은 빈도 낡음 처리) 노드가 연결하는 훅. 기본은 구독 없음. */
    fun attachWindowDraw(onDraw: () -> Unit) {}

    /** 호스트 창 소유 홀드가 소스 갱신을 막는 구간(페이지 전환)인지 렌더러가 물을 수 있도록 노드가 연결하는 훅. 기본은 연결 없음. */
    fun attachFrozen(frozen: () -> Boolean) {}

    /** 렌더러가 스스로 더는 그릴 수 없다고 판단했을 때 노드가 스냅샷 렌더러로 다시 만들도록 [request] 를 연결하는 훅. 기본은 연결 없음. */
    fun attachFallback(request: () -> Unit) {}

    /** 렌더러가 호스트 창에 붙어야 할 때(창 그리기 신호 구독 등) 노드 attach 에서 불리는 훅. */
    fun attachHost(node: DelegatableNode) {}

    /** 지금 바로 화면에 그릴 수 있는 출력이 있는지. 첫 출력 전이나 렌더가 멈춰 그릴 출력이 없는 동안 false. 스냅샷·셰이더 경로는 항상 true. */
    val hasOutput: Boolean get() = true

    /** 정점·효과 체인 같은 자원을 지금까지 다시 만든 누적 횟수(디버그 계수용). */
    val rebuildCount: Int

    /** 렌더러가 소유한 숨김 대상 층. 노드 소유 층과 합쳐 멤버 숨김 목록이 된다. */
    val hiddenLayers: List<HideableLayer>

    /** 양자화 키가 바뀌어 효과를 다시 만들었으면 true. 위치는 키에 포함되지 않는다. */
    fun update(spec: GlassSpec, size: Size, density: Float, rtl: Boolean): Boolean

    /**
     * [inputs] 는 소스 목록 순서(아래부터)이고 입력마다 [SourceInput.g] 를 가진다. [transform] 은 F14, [progress] 는 누름 진행도 π.
     * [behind] 는 입력 앞에 같은 효과 층에 기록된다.
     */
    fun draw(scope: DrawScope, inputs: List<SourceInput>, transform: Transform14, progress: Float, behind: (DrawScope.() -> Unit)? = null)

    fun release()
}
