# 국내 한글 AAC 키보드 조사

[배리어프리 AAC 키보드](https://github.com/B0neh3ad/BarrierFreeKeyboard/tree/92a207662b0d1591db67941857c380616067d248) 공개 코드 기준입니다. 실기기에서의 동작과 현재 스토어 배포 여부는 확인하지 못했습니다.

## 학생이 쓰는 모습

- 일반 자판과 AAC 자판을 버튼으로 전환합니다. 일반 자판에는 한글 입력 기능이 있습니다.
- 위쪽에서 주제 목록을 좌우로 넘기고, 아래쪽에서 한 줄에 네 장씩 배치된 그림을 고릅니다.
- ‘대화’에는 ‘도와주세요’, ‘저는 AAC를 사용해서 대화합니다’ 등이 있습니다. 그림을 누르면 연결된 글과 뒤의 공백이 현재 입력창에 들어갑니다. AAC 사용 안내도 직접 고르는 문구입니다.

## 설정하는 모습

앱에서 안드로이드 키보드 설정을 열 수 있고 자체 설정 화면도 있습니다. 다만 AAC 설정 화면에는 아직 지원하지 않는다고 적혀 있습니다. 교사가 앱에서 카드를 직접 만드는 기능은 확인하지 못했습니다.

## 우리 앱에 적용할 제안

1. APK 하나에 키보드와 홈 화면에서 여는 설정 앱을 함께 담습니다. 처음에는 ‘키보드 켜기 → 키보드 선택하기 → 그림으로 입력해 보기’ 순서로 안내합니다.
2. 설정 앱에서 ‘사진 고르기 → 카드 이름과 입력할 글 정하기 → 눌러 보고 저장하기’로 안내합니다. 예를 들어 ‘물’ 사진을 누르면 ‘물 마시고 싶어요’가 입력됩니다.
3. 학생에게 맞게 한 줄에 표시할 카드 수를 조절합니다. 주소 등 개인정보가 담긴 카드는 입력 전에 확인하도록 제안합니다.
4. AI 대화용 안내는 꺼짐, 처음, 끝 중 선택하도록 제안합니다. 끝에 붙일 때는 학생이 ‘문장 완성’을 누르는 방식을 검토합니다. 다른 앱의 전송 버튼을 키보드가 항상 감지할 수는 없습니다.

## 확인한 자료

- [키보드와 앱 화면 등록](https://github.com/B0neh3ad/BarrierFreeKeyboard/blob/main/app/src/main/AndroidManifest.xml)
- [자판 전환 및 문구 등록](https://github.com/B0neh3ad/BarrierFreeKeyboard/blob/main/app/src/main/java/com/example/barrierfreekeyboard/ui/KeyboardService.kt)
- [화면 구성](https://github.com/B0neh3ad/BarrierFreeKeyboard/blob/main/app/src/main/res/layout/keyboard_aac.xml)과 [그림 선택 동작](https://github.com/B0neh3ad/BarrierFreeKeyboard/blob/main/app/src/main/java/com/example/barrierfreekeyboard/ui/keyboardview/aac/SymbolRecyclerViewAdapter.kt)
- [앱 첫 화면](https://github.com/B0neh3ad/BarrierFreeKeyboard/blob/main/app/src/main/java/com/example/barrierfreekeyboard/ui/MainActivity.kt)과 [AAC 설정](https://github.com/B0neh3ad/BarrierFreeKeyboard/blob/main/app/src/main/res/xml/aac_keyboard_pref_screen.xml)
