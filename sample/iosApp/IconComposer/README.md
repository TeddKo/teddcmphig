# Icon Composer 레이어 (iOS 26 Liquid Glass 아이콘)

이 폴더의 레이어는 `tools/icons/build_icons.sh` 로 생성한다. Xcode 프로젝트가 생기면 아래 순서로 `AppIcon.icon` 을 만든다.

## 레이어

| 파일 | 용도 |
|---|---|
| `bg-1024.png` / `.svg` | 배경 (Default) |
| `bg-1024-dark.png` / `.svg` | 배경 (Dark) |
| `fg-1024-ios.png` / `.svg` | 전경: 불투명 3타일(하단 hue 그라디언트, 중간 #DCE6FF, 상단 #FFFFFF, 틈 절단). Liquid Glass 효과는 Icon Composer 가 입힌다 |
| `fg-1024.png` / `fg-1024-dark.png` | 반투명 유리 모사 전경(비 iOS 플랫폼용 정적 폴백). Icon Composer 에는 사용하지 않는다 |

## `.icon` 만들기

1. Icon Composer 실행 후 새 문서 생성, 캔버스 1024x1024.
2. `bg-1024.svg` 를 배경 레이어로, `fg-1024-ios.svg` 를 전경 그룹으로 임포트한다(SVG 우선, 마스크 없는 정사각 그대로).
3. 전경 그룹에서 Specular / Translucency / Shadow 를 조정한다(레이어에 효과를 굽지 않는다).
4. Appearance 를 Dark 로 전환해 배경만 `bg-1024-dark.svg` 로 교체한다. Tinted / Clear 는 시스템 생성값을 확인하고 필요하면 전경 단색을 지정한다.
5. `AppIcon.icon` 으로 저장해 `iosApp/iosApp/` 에 추가하고 Build Settings 의 `ASSETCATALOG_COMPILER_APPICON_NAME` 을 `AppIcon` 으로 둔다.

`.icon` 번들 내부는 수작업 편집하지 않는다. `Assets.xcassets/AppIcon.appiconset` 의 1024 PNG(Any/Dark/Tinted)는 `.icon` 이 없을 때의 폴백이다.
