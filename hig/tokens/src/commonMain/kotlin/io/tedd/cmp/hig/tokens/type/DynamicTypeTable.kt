// 생성물: tools/gen_typetable.py (입력 type.json, iOS 26.5). 손편집 금지.
package io.tedd.cmp.hig.tokens.type

class HigTypeSpec(val size: Float, val lineHeight: Float, val tracking: Float, val weight: Int, val emphasizedWeight: Int, val emphasizedTracking: Float)

object DynamicTypeTable {
    /** [HigContentSize.ordinal][HigTextStyle.ordinal] */
    val specs: Array<Array<HigTypeSpec>> = arrayOf(
        arrayOf( // XSmall
            HigTypeSpec(31.000f, 36.994f, 0.401f, 400, 700, 0.401f), // largeTitle
            HigTypeSpec(25.000f, 29.834f, 0.140f, 400, 700, 0.140f), // title1
            HigTypeSpec(19.000f, 22.674f, -0.445f, 400, 700, -0.445f), // title2
            HigTypeSpec(17.000f, 20.287f, -0.432f, 400, 700, -0.432f), // title3
            HigTypeSpec(14.000f, 16.707f, -0.150f, 600, 600, -0.150f), // headline
            HigTypeSpec(14.000f, 16.707f, -0.150f, 400, 600, -0.150f), // body
            HigTypeSpec(13.000f, 15.514f, -0.076f, 400, 600, -0.076f), // callout
            HigTypeSpec(12.000f, 14.320f, 0.000f, 400, 600, 0.000f), // subheadline
            HigTypeSpec(12.000f, 14.320f, 0.000f, 400, 600, 0.000f), // footnote
            HigTypeSpec(11.000f, 13.127f, 0.064f, 400, 600, 0.064f), // caption1
            HigTypeSpec(11.000f, 13.127f, 0.064f, 400, 600, 0.064f), // caption2
        ),
        arrayOf( // Small
            HigTypeSpec(32.000f, 38.188f, 0.406f, 400, 700, 0.406f), // largeTitle
            HigTypeSpec(26.000f, 31.027f, 0.216f, 400, 700, 0.216f), // title1
            HigTypeSpec(20.000f, 23.867f, -0.449f, 400, 700, -0.449f), // title2
            HigTypeSpec(18.000f, 21.480f, -0.439f, 400, 700, -0.439f), // title3
            HigTypeSpec(15.000f, 17.900f, -0.234f, 600, 600, -0.234f), // headline
            HigTypeSpec(15.000f, 17.900f, -0.234f, 400, 600, -0.234f), // body
            HigTypeSpec(14.000f, 16.707f, -0.150f, 400, 600, -0.150f), // callout
            HigTypeSpec(13.000f, 15.514f, -0.076f, 400, 600, -0.076f), // subheadline
            HigTypeSpec(12.000f, 14.320f, 0.000f, 400, 600, 0.000f), // footnote
            HigTypeSpec(11.000f, 13.127f, 0.064f, 400, 600, 0.064f), // caption1
            HigTypeSpec(11.000f, 13.127f, 0.064f, 400, 600, 0.064f), // caption2
        ),
        arrayOf( // Medium
            HigTypeSpec(33.000f, 39.381f, 0.399f, 400, 700, 0.399f), // largeTitle
            HigTypeSpec(27.000f, 32.221f, 0.297f, 400, 700, 0.297f), // title1
            HigTypeSpec(21.000f, 25.061f, -0.359f, 400, 700, -0.359f), // title2
            HigTypeSpec(19.000f, 22.674f, -0.445f, 400, 700, -0.445f), // title3
            HigTypeSpec(16.000f, 19.094f, -0.313f, 600, 600, -0.313f), // headline
            HigTypeSpec(16.000f, 19.094f, -0.313f, 400, 600, -0.313f), // body
            HigTypeSpec(15.000f, 17.900f, -0.234f, 400, 600, -0.234f), // callout
            HigTypeSpec(14.000f, 16.707f, -0.150f, 400, 600, -0.150f), // subheadline
            HigTypeSpec(12.000f, 14.320f, 0.000f, 400, 600, 0.000f), // footnote
            HigTypeSpec(11.000f, 13.127f, 0.064f, 400, 600, 0.064f), // caption1
            HigTypeSpec(11.000f, 13.127f, 0.064f, 400, 600, 0.064f), // caption2
        ),
        arrayOf( // Large
            HigTypeSpec(34.000f, 40.574f, 0.390f, 400, 700, 0.390f), // largeTitle
            HigTypeSpec(28.000f, 33.414f, 0.383f, 400, 700, 0.383f), // title1
            HigTypeSpec(22.000f, 26.254f, -0.258f, 400, 700, -0.258f), // title2
            HigTypeSpec(20.000f, 23.867f, -0.449f, 400, 700, -0.449f), // title3
            HigTypeSpec(17.000f, 20.287f, -0.432f, 600, 600, -0.432f), // headline
            HigTypeSpec(17.000f, 20.287f, -0.432f, 400, 600, -0.432f), // body
            HigTypeSpec(16.000f, 19.094f, -0.313f, 400, 600, -0.313f), // callout
            HigTypeSpec(15.000f, 17.900f, -0.234f, 400, 600, -0.234f), // subheadline
            HigTypeSpec(13.000f, 15.514f, -0.076f, 400, 600, -0.076f), // footnote
            HigTypeSpec(12.000f, 14.320f, 0.000f, 400, 600, 0.000f), // caption1
            HigTypeSpec(11.000f, 13.127f, 0.064f, 400, 600, 0.064f), // caption2
        ),
        arrayOf( // XLarge
            HigTypeSpec(36.000f, 42.961f, 0.369f, 400, 700, 0.369f), // largeTitle
            HigTypeSpec(30.000f, 35.801f, 0.396f, 400, 700, 0.396f), // title1
            HigTypeSpec(24.000f, 28.641f, 0.070f, 400, 700, 0.070f), // title2
            HigTypeSpec(22.000f, 26.254f, -0.258f, 400, 700, -0.258f), // title3
            HigTypeSpec(19.000f, 22.674f, -0.445f, 600, 600, -0.445f), // headline
            HigTypeSpec(19.000f, 22.674f, -0.445f, 400, 600, -0.445f), // body
            HigTypeSpec(18.000f, 21.480f, -0.439f, 400, 600, -0.439f), // callout
            HigTypeSpec(17.000f, 20.287f, -0.432f, 400, 600, -0.432f), // subheadline
            HigTypeSpec(15.000f, 17.900f, -0.234f, 400, 600, -0.234f), // footnote
            HigTypeSpec(14.000f, 16.707f, -0.150f, 400, 600, -0.150f), // caption1
            HigTypeSpec(13.000f, 15.514f, -0.076f, 400, 600, -0.076f), // caption2
        ),
        arrayOf( // XXLarge
            HigTypeSpec(38.000f, 45.348f, 0.371f, 400, 700, 0.371f), // largeTitle
            HigTypeSpec(32.000f, 38.188f, 0.406f, 400, 700, 0.406f), // title1
            HigTypeSpec(26.000f, 31.027f, 0.216f, 400, 700, 0.216f), // title2
            HigTypeSpec(24.000f, 28.641f, 0.070f, 400, 700, 0.070f), // title3
            HigTypeSpec(21.000f, 25.061f, -0.359f, 600, 600, -0.359f), // headline
            HigTypeSpec(21.000f, 25.061f, -0.359f, 400, 600, -0.359f), // body
            HigTypeSpec(20.000f, 23.867f, -0.449f, 400, 600, -0.449f), // callout
            HigTypeSpec(19.000f, 22.674f, -0.445f, 400, 600, -0.445f), // subheadline
            HigTypeSpec(17.000f, 20.287f, -0.432f, 400, 600, -0.432f), // footnote
            HigTypeSpec(16.000f, 19.094f, -0.313f, 400, 600, -0.313f), // caption1
            HigTypeSpec(15.000f, 17.900f, -0.234f, 400, 600, -0.234f), // caption2
        ),
        arrayOf( // XXXLarge
            HigTypeSpec(40.000f, 47.734f, 0.371f, 400, 700, 0.371f), // largeTitle
            HigTypeSpec(34.000f, 40.574f, 0.390f, 400, 700, 0.390f), // title1
            HigTypeSpec(28.000f, 33.414f, 0.383f, 400, 700, 0.383f), // title2
            HigTypeSpec(26.000f, 31.027f, 0.216f, 400, 700, 0.216f), // title3
            HigTypeSpec(23.000f, 27.447f, -0.101f, 600, 600, -0.101f), // headline
            HigTypeSpec(23.000f, 27.447f, -0.101f, 400, 600, -0.101f), // body
            HigTypeSpec(22.000f, 26.254f, -0.258f, 400, 600, -0.258f), // callout
            HigTypeSpec(21.000f, 25.061f, -0.359f, 400, 600, -0.359f), // subheadline
            HigTypeSpec(19.000f, 22.674f, -0.445f, 400, 600, -0.445f), // footnote
            HigTypeSpec(18.000f, 21.480f, -0.439f, 400, 600, -0.439f), // caption1
            HigTypeSpec(17.000f, 20.287f, -0.432f, 400, 600, -0.432f), // caption2
        ),
        arrayOf( // AX1
            HigTypeSpec(44.000f, 52.508f, 0.365f, 400, 700, 0.365f), // largeTitle
            HigTypeSpec(38.000f, 45.348f, 0.371f, 400, 700, 0.371f), // title1
            HigTypeSpec(34.000f, 40.574f, 0.390f, 400, 700, 0.390f), // title2
            HigTypeSpec(31.000f, 36.994f, 0.401f, 400, 700, 0.401f), // title3
            HigTypeSpec(28.000f, 33.414f, 0.383f, 600, 600, 0.383f), // headline
            HigTypeSpec(28.000f, 33.414f, 0.383f, 400, 600, 0.383f), // body
            HigTypeSpec(26.000f, 31.027f, 0.216f, 400, 600, 0.216f), // callout
            HigTypeSpec(25.000f, 29.834f, 0.140f, 400, 600, 0.140f), // subheadline
            HigTypeSpec(23.000f, 27.447f, -0.101f, 400, 600, -0.101f), // footnote
            HigTypeSpec(22.000f, 26.254f, -0.258f, 400, 600, -0.258f), // caption1
            HigTypeSpec(20.000f, 23.867f, -0.449f, 400, 600, -0.449f), // caption2
        ),
        arrayOf( // AX2
            HigTypeSpec(48.000f, 57.281f, 0.352f, 400, 700, 0.352f), // largeTitle
            HigTypeSpec(43.000f, 51.314f, 0.367f, 400, 700, 0.367f), // title1
            HigTypeSpec(39.000f, 46.541f, 0.371f, 400, 700, 0.371f), // title2
            HigTypeSpec(37.000f, 44.154f, 0.370f, 400, 700, 0.370f), // title3
            HigTypeSpec(33.000f, 39.381f, 0.399f, 600, 600, 0.399f), // headline
            HigTypeSpec(33.000f, 39.381f, 0.399f, 400, 600, 0.399f), // body
            HigTypeSpec(32.000f, 38.188f, 0.406f, 400, 600, 0.406f), // callout
            HigTypeSpec(30.000f, 35.801f, 0.396f, 400, 600, 0.396f), // subheadline
            HigTypeSpec(27.000f, 32.221f, 0.297f, 400, 600, 0.297f), // footnote
            HigTypeSpec(26.000f, 31.027f, 0.216f, 400, 600, 0.216f), // caption1
            HigTypeSpec(24.000f, 28.641f, 0.070f, 400, 600, 0.070f), // caption2
        ),
        arrayOf( // AX3
            HigTypeSpec(52.000f, 62.055f, 0.330f, 400, 700, 0.330f), // largeTitle
            HigTypeSpec(48.000f, 57.281f, 0.352f, 400, 700, 0.352f), // title1
            HigTypeSpec(44.000f, 52.508f, 0.365f, 400, 700, 0.365f), // title2
            HigTypeSpec(43.000f, 51.314f, 0.367f, 400, 700, 0.367f), // title3
            HigTypeSpec(40.000f, 47.734f, 0.371f, 600, 600, 0.371f), // headline
            HigTypeSpec(40.000f, 47.734f, 0.371f, 400, 600, 0.371f), // body
            HigTypeSpec(38.000f, 45.348f, 0.371f, 400, 600, 0.371f), // callout
            HigTypeSpec(36.000f, 42.961f, 0.369f, 400, 600, 0.369f), // subheadline
            HigTypeSpec(33.000f, 39.381f, 0.399f, 400, 600, 0.399f), // footnote
            HigTypeSpec(32.000f, 38.188f, 0.406f, 400, 600, 0.406f), // caption1
            HigTypeSpec(29.000f, 34.607f, 0.389f, 400, 600, 0.389f), // caption2
        ),
        arrayOf( // AX4
            HigTypeSpec(56.000f, 66.828f, 0.301f, 400, 700, 0.301f), // largeTitle
            HigTypeSpec(53.000f, 63.248f, 0.323f, 400, 700, 0.323f), // title1
            HigTypeSpec(50.000f, 59.668f, 0.342f, 400, 700, 0.342f), // title2
            HigTypeSpec(49.000f, 58.475f, 0.347f, 400, 700, 0.347f), // title3
            HigTypeSpec(47.000f, 56.088f, 0.356f, 600, 600, 0.356f), // headline
            HigTypeSpec(47.000f, 56.088f, 0.356f, 400, 600, 0.356f), // body
            HigTypeSpec(44.000f, 52.508f, 0.365f, 400, 600, 0.365f), // callout
            HigTypeSpec(42.000f, 50.121f, 0.369f, 400, 600, 0.369f), // subheadline
            HigTypeSpec(38.000f, 45.348f, 0.371f, 400, 600, 0.371f), // footnote
            HigTypeSpec(37.000f, 44.154f, 0.370f, 400, 600, 0.370f), // caption1
            HigTypeSpec(34.000f, 40.574f, 0.390f, 400, 600, 0.390f), // caption2
        ),
        arrayOf( // AX5
            HigTypeSpec(60.000f, 71.602f, 0.264f, 400, 700, 0.264f), // largeTitle
            HigTypeSpec(58.000f, 69.215f, 0.283f, 400, 700, 0.283f), // title1
            HigTypeSpec(56.000f, 66.828f, 0.301f, 400, 700, 0.301f), // title2
            HigTypeSpec(55.000f, 65.635f, 0.309f, 400, 700, 0.309f), // title3
            HigTypeSpec(53.000f, 63.248f, 0.323f, 600, 600, 0.323f), // headline
            HigTypeSpec(53.000f, 63.248f, 0.323f, 400, 600, 0.323f), // body
            HigTypeSpec(51.000f, 60.861f, 0.336f, 400, 600, 0.336f), // callout
            HigTypeSpec(49.000f, 58.475f, 0.347f, 400, 600, 0.347f), // subheadline
            HigTypeSpec(44.000f, 52.508f, 0.365f, 400, 600, 0.365f), // footnote
            HigTypeSpec(43.000f, 51.314f, 0.367f, 400, 600, 0.367f), // caption1
            HigTypeSpec(40.000f, 47.734f, 0.371f, 400, 600, 0.371f), // caption2
        ),
    )
}
