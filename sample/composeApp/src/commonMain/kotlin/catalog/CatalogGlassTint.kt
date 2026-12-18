package io.tedd.cmp.hig.sample.catalog

import io.tedd.cmp.hig.components.foundation.HigGlassTint

/** 설정의 틴트 강도 슬라이더 값을 카탈로그 테마에 넘길 [HigGlassTint] 로 변환. */
internal fun catalogGlassTint(settings: CatalogSettings): HigGlassTint = HigGlassTint.Amount(settings.glassTintAmount)
