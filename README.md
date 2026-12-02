# Owl Lockscreen

안드로이드 **라이브 배경화면** 앱입니다. 한국시간(UTC+9)에 맞춰 낮·해질녘·밤 장면이 바뀌고, 알림이 오면 나뭇가지 위 부엉이가 **알림을 보낸 앱의 아이콘**을 물고 있습니다. 문자·메일 알림이 오면 아이콘 대신 **편지지**를 뭅니다.

- 눈 깜빡임, 반짝이는 별, 반딧불이, 떨어지는 나뭇잎, 낮 햇살 애니메이션
- 알림 개수 배지, 새 알림이 오면 아이콘이 톡 튀어나오는 효과
- 화면이 보일 때만 약 30fps로 그리고, 꺼져 있으면 멈춤

> 이 저장소에는 **중립적인 기본 그림**(단순한 부엉이)만 들어 있습니다. 직접 그리거나 사용 권리가 있는 그림으로 바꾸는 방법은 [내 그림 넣기](#내-그림-넣기)를 보세요.

## 동작 흐름

### 전체 구조

```mermaid
flowchart LR
    subgraph Android["안드로이드 시스템"]
        N["앱에서 알림 발생"]
        WM["배경화면 (홈·잠금화면)"]
    end

    subgraph App["Owl Lockscreen 앱"]
        L["OwlNotificationListener<br/>알림 감시"]
        S[("NotificationStore<br/>알림 목록 + 아이콘 캐시")]
        E["OwlWallpaperService<br/>배경화면 엔진"]
        SC["OwlScene<br/>장면 그리기"]
        M["MainActivity<br/>설정 · 미리보기"]
    end

    N -->|"게시 / 삭제"| L
    L -->|"관련 알림만 걸러서 갱신"| S
    S -->|"변경 알림"| E
    E -->|"최신 앱 아이콘 / 편지지 / 개수"| SC
    SC -->|"매 프레임 그리기"| WM
    M -->|"알림 접근 허용 · 배경화면 설정"| Android
    M -.->|"같은 장면 미리보기"| SC
```

### 알림 → 부엉이가 무는 것

```mermaid
flowchart TD
    A["알림 게시/삭제"] --> B{"이 앱 자신의 알림?"}
    B -- 예 --> X["무시"]
    B -- 아니오 --> C{"진행 중·삭제 불가 알림?<br/>(음악, 다운로드 등)"}
    C -- 예 --> X
    C -- 아니오 --> D{"그룹 요약 / 서비스·진행률 알림?"}
    D -- 예 --> X
    D -- 아니오 --> F["알림 목록에 추가<br/>(게시 시간 순)"]
    F --> G{"남은 알림이 있나?"}
    G -- 없음 --> H["아무것도 물지 않음"]
    G -- 있음 --> I["가장 최근 알림 선택"]
    I --> J{"문자·메일 알림?<br/>기본 SMS 앱 · smsto/mailto 처리 앱 ·<br/>EMAIL 카테고리"}
    J -- 예 --> K["✉️ 편지지를 묾"]
    J -- 아니오 --> L{"앱 아이콘을 불러올 수 있나?"}
    L -- 예 --> M["앱 아이콘을 묾"]
    L -- 아니오 --> K
    K --> N["알림이 2개 이상이면 개수 배지"]
    M --> N
```

### 시간대별 장면 (한국시간 기준)

```mermaid
flowchart LR
    T0["04:30"] -->|"새벽: 밤→낮 전환"| T1["07:00"]
    T1 -->|"낮 그림 + 햇살"| T2["17:00"]
    T2 -->|"해질녘: 노을빛, 낮→밤 전환"| T3["19:30"]
    T3 -->|"밤 그림 + 별 + 반딧불이"| T0
```

### 한 프레임 그리기

```mermaid
flowchart TD
    A["프레임 시작 (약 33ms마다, 화면이 보일 때만)"] --> B["한국시간 → 낮 비율 · 노을 정도 계산"]
    B --> C["밤 그림 그리기"]
    C --> D["낮 그림을 낮 비율만큼 겹치기 + 햇살"]
    D --> E["별(밤) · 반딧불이 · 나뭇잎"]
    E --> F["눈 깜빡임 (3~6초마다)"]
    F --> G{"알림 있음?"}
    G -- 예 --> H["부리 아래에 아이콘/편지지 + 배지"]
    G -- 아니오 --> I
    H --> I["해질녘·새벽이면 노을빛 덧칠"]
    I --> J{"아직 화면에 보이나?"}
    J -- 예 --> A
    J -- 아니오 --> K["멈춤 (배터리 절약)"]
```

## 프로젝트 구조

| 파일 | 역할 |
|---|---|
| `app/src/main/java/.../OwlScene.kt` | 장면 그리기 (시간대 전환, 애니메이션, 무는 아이템). 좌표는 원본 그림(704×1520) 기준 |
| `app/src/main/java/.../OwlWallpaperService.kt` | 라이브 배경화면 엔진. 보일 때만 프레임 루프 실행 |
| `app/src/main/java/.../OwlNotificationListener.kt` | 알림 감시, 관련 알림 걸러내기, 문자·메일 판별 |
| `app/src/main/java/.../NotificationStore.kt` | 알림 목록 공유, 앱 아이콘 캐시 |
| `app/src/main/java/.../MainActivity.kt` | 설정 화면 (알림 접근 · 배경화면 설정 · 미리보기 · 시간 슬라이더) |
| `tools/make_placeholders.js` | 기본 그림(`owl_day.png`, `owl_night.png`) 생성 스크립트 |

## 빌드 & 설치

요구 사항: Android Studio(또는 JDK 17~21 + Android SDK 35), 안드로이드 9(API 28) 이상 기기.

1. Android Studio에서 이 폴더를 엽니다 (**File → Open**).
2. 기기를 USB 디버깅으로 연결하고 ▶ 실행합니다. 명령줄에서는:
   ```bash
   ./gradlew installDebug
   ```
3. 앱에서 **① 알림 접근 허용** → 목록에서 이 앱 켜기
4. **② 배경화면으로 설정** → "홈 화면 및 잠금화면" 선택

> 앱을 다시 설치하면 기기에 따라 배경화면이 기본값으로 돌아갈 수 있습니다. 그럴 땐 ②를 다시 눌러 주세요.

## 내 그림 넣기

프로젝트 루트에 `private/res` 폴더를 만들면 그 안의 리소스가 기본 그림을 **덮어씁니다**. 이 폴더는 `.gitignore`에 있어서 저장소에 올라가지 않습니다.

```
private/res/
├── drawable-nodpi/
│   ├── owl_night.webp     # 밤 장면 (권장 704×1520, png/webp/jpg)
│   ├── owl_day.webp       # 낮 장면 (밤 장면과 같은 구도)
│   └── my_icon.webp       # (선택) 앱 아이콘용 정사각형 그림
├── drawable/
│   └── ic_launcher_bg.xml # (선택) 앱 아이콘
└── values/
    └── strings.xml        # (선택) 앱 이름
```

앱 아이콘 예시 (`private/res/drawable/ic_launcher_bg.xml`):

```xml
<inset xmlns:android="http://schemas.android.com/apk/res/android"
    android:drawable="@drawable/my_icon"
    android:inset="7.5%" />
```

앱 이름 예시 (`private/res/values/strings.xml`):

```xml
<resources>
    <string name="app_name">내 부엉이</string>
</resources>
```

그림을 바꾸면 `OwlScene.kt` 맨 위의 좌표(`EYES` 눈 위치, `BEAK_X`/`BEAK_Y` 부리 위치, `OWL_*` 몸통 영역, `MOON_*` 달 위치)를 새 그림에 맞게 조정하세요. 좌표는 704×1520 기준이며, 다른 크기의 그림도 비율에 맞게 자동으로 맞춰집니다.

## 권한

- **알림 접근** (`NotificationListenerService`): 어떤 앱이 알림을 보냈는지 확인합니다. 알림 내용은 저장하거나 외부로 보내지 않고, 패키지 이름과 게시 시간만 기기 안에서 씁니다.
- **패키지 조회** (`<queries>`): 알림을 보낸 앱의 아이콘을 불러오고, 문자·메일 앱을 찾는 데 씁니다.
