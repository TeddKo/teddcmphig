package io.tedd.cmp.hig.glass.gl

/** 화면 안 글래스가 GL 렌더 경로에 들어선 그리기 횟수. 모듈 밖 계측 테스트가 리플렉션으로 렌더 여부를 관찰하는 전용 관측점이며 UI 스레드에서 증가하고 다른 스레드에서 읽는다. 비용은 그리기마다 volatile 읽기·쓰기 각 1회이며, 필드 이름은 계측 테스트의 리플렉션 키라 바꾸면 함께 고친다. */
internal object GlDrawProbe {
    @Volatile
    @JvmField
    var insideDraws: Int = 0
}
