package io.tedd.cmp.hig.sample.catalog

import io.tedd.cmp.hig.components.foundation.HigGlassTint

/** 설정의 틴트 강도 슬라이더 값을 카탈로그 테마에 넘길 [HigGlassTint] 로 변환. 고른 값이 없으면 바깥 테마 강도 [inherited]. */
internal fun catalogGlassTint(settings: CatalogSettings, inherited: HigGlassTint): HigGlassTint =
    settings.glassTintAmount?.let { HigGlassTint.Amount(it) } ?: inherited
