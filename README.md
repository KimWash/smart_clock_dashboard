# Smart Clock Dashboard

Lenovo Smart Clock 2(및 일반 안드로이드 기기)용 홈/런처 앱. 기본 클럭 디자인을
따르면서 **한국 미세먼지 정보**와 날씨를 함께 표시한다.

기본 화면은 가로(800×480 기준)이며 **날씨/주야에 따라 바뀌는 애니메이션 배경** 위에:

- 중앙: 대형 시계 + 날씨 설명
- 상단 중앙: 날씨 아이콘 + 기온
- 좌상단: 미세먼지 등급 칩(등급별 색상)
- 하단: 미세/초미세 농도(µg/m³, 등급 색상)
- 우상단: 설정(톱니) — 길게 누르거나 톱니 탭 → 설정 화면

### 날씨 애니메이션 배경 (`WeatherBackground.kt`)
OpenWeather condition id + 주/야로 장면을 골라 Compose `Canvas`(프레임 클럭)로 그린다.
- 맑은 밤: 짙은 블루 + 반짝이는 별 / 맑은 낮: 블루 + 코너 햇빛 블룸
- 흐림: 상단에 소프트 radial 퍼프 구름 + 블러(API 31+) / 비·눈: 강수 파티클 / 뇌우: 섬광
- 배경 밝기에 맞춰 글자색 자동 전환(밝은 낮 장면=어두운 글자).
- 측정소 좌표 변환은 `TmProjection.kt`(WGS84→EPSG:5181 중부원점 TM).

## 기술 스택

- Kotlin, Jetpack Compose (Material3)
- 수동 DI (`AppContainer`), MVVM (`ClockViewModel`)
- Retrofit + OkHttp + kotlinx.serialization
- DataStore (설정 저장)
- compileSdk 35 / minSdk 26

## 데이터 소스

| 항목 | API | 인증 |
|------|-----|------|
| 위치 | ipwho.is (공인 IP 기반) | 키 불필요 |
| 날씨 | OpenWeather Current Weather | API 키 |
| 미세먼지 | 에어코리아(공공데이터포털) | 공공데이터 키 |

### 위치 결정 순서
1. **IP 기반 자동**(기본): 공인 IP → 위경도. WiFi 고정형 기기에 적합(GPS 불필요).
2. 실패 시 설정에 저장한 **수동 좌표**(기본 서울시청).

### 미세먼지 측정소 선택
- **AUTO**: 위경도 → 역지오코딩(동/구) → `getTMStdrCrdnt`(TM좌표)
  → `getNearbyMsrstnList`(근접 측정소) → `getMsrstnAcctoRltmMesureDnsty`(실시간 농도).
  - ⚠️ 에어코리아 **"대기오염정보"**와 **"측정소정보"** 두 API 모두 활용신청/승인이 필요하다.
    승인 직후에는 게이트웨이 반영까지 수십 분~수 시간 걸릴 수 있다(그 전엔 403).
- **MANUAL**: 측정소명을 직접 입력해 `getMsrstnAcctoRltmMesureDnsty`로 바로 조회
  (대기오염정보 API만 승인되면 동작). 측정소명은 보통 구/시 단위(예: `종로구`, `노원구`).

## 설정

앱 우상단 톱니(또는 화면 길게 누르기) → 설정:
- OpenWeather / 에어코리아 API 키 (에어코리아는 **디코딩 키** 입력 — Retrofit이 재인코딩)
- 측정소: 현재 위치 자동 / 직접 입력
- 위치: IP 자동 on/off, off 시 위경도 수동 입력
- 24시간 형식 토글
- 재실 감지: 페어링할 아이폰 선택, 외출 시 자동 제어할 IoT 기기 선택

### 재실 감지 (아이폰 블루투스, `BluetoothPresenceManager` / `PresenceRepository`)

시스템 블루투스 설정에서 아이폰을 **Classic 페어링(본딩)** 해두면, 앱이 그 고정 주소를
대상으로 ACL 연결 브로드캐스트 + 주기적 SDP 프로빙(`fetchUuidsWithSdp`)을 조합해
재실/외출을 추정한다. `PresenceMonitorService`(포그라운드 서비스)가 상시 감시하며,
설정에서 감지를 켜고 아이폰을 지정하면 자동으로 기동/중지된다.

- **왜 BLE 스캔이 아닌가**: iOS는 BLE 광고 MAC 주소를 주기적으로 랜덤화하고
  백그라운드에서 안정적인 식별자를 광고하지 않아, 패시브 스캔으로는 특정 아이폰을
  지속 추적할 수 없다. Classic 본딩 주소는 고정이므로 이를 이용한다.
- **디바운스**: 프로브 1회 성공 → 즉시 재실. 연속 3회(약 3~5분) 실패 → 외출.
  iOS가 화면 꺼진 유휴 상태에서 SDP 응답을 건너뛰는 경우가 있어, 단발성 실패로
  오탐하지 않도록 외출 판정만 디바운스한다.
- **자동화(선택)**: "외출 시 자동 제어"를 켜고 대상 IoT 기기를 고르면, 외출 판정 시
  꺼지고 재실로 복귀하면 다시 켜진다(`IotRepository` 연동).
- 위치 권한은 필요 없다(근처 미지 기기를 스캔하는 것이 아니라 이미 페어링된 기기만
  대상으로 하기 때문). Android 12+에서는 `BLUETOOTH_CONNECT` 런타임 권한이 필요하다.

> 기본 키는 `SettingsRepository.kt`의 `DEFAULT_*` 상수에 들어 있다.
> 공개 저장소에 올릴 때는 키를 비우고 설정 화면에서 입력하도록 바꾸는 것을 권장.

## 빌드 / 실행

```bash
# 디버그 APK
./gradlew :app:assembleDebug
# 산출물: app/build/outputs/apk/debug/app-debug.apk

# 에뮬레이터/기기 설치
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`local.properties`에 `sdk.dir`가 필요하다.

## 기기 배포 (Lenovo Smart Clock 2)

- 루팅/커스텀 펌웨어 상태에서 위 APK를 설치하면, MAIN/HOME 인텐트 필터가 있어
  기본 홈(런처) 선택 모달이 뜬다. 이 앱을 기본 런처로 지정하면 시계 대시보드로 동작.
- 화면 상시 점등(`FLAG_KEEP_SCREEN_ON`) 적용됨.

## 한계 / TODO

- 알람/타이머 기능 없음(원본 기본앱의 알람 아이콘은 현재 설정 진입용 톱니로 대체).
- 날씨는 현재값만(예보 미표시).
- AUTO 측정소는 역지오코딩 품질/측정소정보 API 승인에 의존. 안 되면 MANUAL 권장.
- 미세먼지 등급 색상은 에어코리아 표준(좋음 파랑 / 보통 초록 / 나쁨 노랑 / 매우나쁨 빨강).
- 재실 감지는 iOS의 SDP 응답 지연/회피로 100% 정확하지 않을 수 있다(디바운스로 완화).
# smart_clock_dashboard
