# MissAV DL

missav.ws のページを開いて、再生で流れる HLS ストリームを検出し、ネイティブで保存する個人用 Android アプリ。

## 構成

- WebView でページを開く（Cloudflare と JS は WebView に任せる）
- shouldInterceptRequest で c.surrit.com/**.m3u8 を検出
- 検出したら最高画質バリアントを選び、OkHttp で分割ダウンロード
- AES-128 は復号、最後に MPEG-TS を MP4 へ再格納
- Foreground service で進捗通知

## ビルド（GitHub Actions）

1. このフォルダをそのまま GitHub の空リポジトリに push
2. Actions タブでビルドが走る（手動なら workflow_dispatch）
3. Artifacts の app-debug をダウンロード、ZIP を展開
4. app-debug.apk を端末へ移してインストール（提供元不明アプリを許可）

## ビルド（ローカル）

Android Studio で開くか、JDK 17 と Android SDK を入れて:

    gradle assembleDebug

## 使い方

1. ブラウザタブで missav のページを開く
2. プレイヤーを再生（数秒でストリームが検出される）
3. 右下のダウンロードボタン → 開始
4. 完了後はダウンロードタブから再生

保存先: Android/data/ws.missav.dl/files/downloads/

## 注意

- セグメント取得には Referer: https://missav.ws/ と UA が必須。無いと 403
- サイト構造が変わったら MissAvResolver の正規表現を直す
- 結合に失敗した場合は TS のまま保存される（VLC 等で再生可）
- 保存は個人利用の範囲という前提
