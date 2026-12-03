package io.tedd.cmp.hig.glass

/** 안정화 전 글래스 엔진 공개 API 표지. */
@RequiresOptIn(message = "글래스 엔진 API 는 아직 안정화되지 않음.")
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY, AnnotationTarget.TYPEALIAS)
annotation class ExperimentalGlassApi
