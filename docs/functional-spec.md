# 機能仕様（IMS）

最終更新: 2026-05-10

## 1. 認証
- ログイン成功時にダッシュボードへ遷移
- ログアウトでセッション破棄
- ログイン成功直後に全対象CSV（`suppliers`, `categories`, `shelves`, `units`, `products`, `users`）を `data/*-export.csv` から取り込み
- ログアウト時に全対象CSV（`suppliers`, `categories`, `shelves`, `units`, `products`, `users`）を `data/*-export.csv` へ出力
- これらの処理は H2 メモリDB上のデータ同期として動作する

## 2. 商品
- URL: `/products`, `/products/new`, `/products/{id}/edit`
- 一覧はページング対応
- 一覧ヘッダーのクリックでソート可能（JANコード、商品名、実数）
- ソート順は昇順/降順を切替可能
- 現在ソート状態はヘッダーの `▲/▼` で表示
- ソート状態は URL パラメータ `sortBy`, `sortDir` で保持
- 一覧表示は `table/list/grid` の3モード切替に対応
- 表示モードは LocalStorage に保存し、次回アクセス時に復元
- 検索API: `/products/search`（JANコード/商品名）
- CSV: `/products/export`, `/products/import`
- 一覧コマンドは `全選択` `解除` `削除`
- 行単位の削除ボタンは表示しない（`編集` のみ）

## 3. 仕入先
- URL: `/suppliers`, `/suppliers/new`, `/suppliers/{id}/edit`
- 一覧ヘッダーのクリックでソート可能（ID、企業名）
- ソート順は昇順/降順を切替可能
- 現在ソート状態はヘッダーの `▲/▼` で表示
- ソート状態は URL パラメータ `sortBy`, `sortDir` で保持
- CSV: `/suppliers/export`, `/suppliers/import`
- 一覧コマンドは `全選択` `解除` `削除`
- 行単位の削除ボタンは表示しない（`修正` のみ）

## 4. 在庫
- 登録/一覧: `/stock`
- 登録区分: `INBOUND`（入庫）, `OUTBOUND`（出庫）, `ADJUST`（調整）
- 計算:
  - 入庫: `現在在庫 + 数量`
  - 出庫: `現在在庫 - 数量`
  - 調整: `現在在庫 + 数量`（数量はマイナス可）
- 数量制約:
  - 入庫/出庫: 1以上の整数
  - 調整: 整数（マイナス可）
- 登録方式:
  - `一括`: 仕入先指定 + `絞込` + 複数商品選択で登録
  - `単品`: JANコード入力で個別登録
- 履歴UNDO:
  - 一覧の対象行からUNDO可能
  - 当日の履歴のみ実行可能
  - UNDO済み履歴は再UNDO不可
- 履歴一覧:
  - ページング対応
  - 先頭に `選択` チェック列を表示
  - 上部に `全選択` `全解除` `削除` コマンドを表示
  - 複数選択の一括削除が可能
  - 削除は履歴データのみ対象（在庫数は巻き戻さない）
- 履歴PDF:
  - 指定日付の履歴をPDF表示/出力可能

## 5. 発注
- 作成: `/orders/new`
- 一覧: `/orders`
- PDFプレビュー: `/orders/{id}/pdf`
- 作成画面上部に `仕入先` `発注日` `作成` `閲覧` を配置
- `作成` は別ウインドウでPDFを開く
- `閲覧` は発注一覧（`/orders`）へ遷移
- 発注対象は2一覧で表示:
  - 現在個数が基本在庫数より少ない商品
  - その他、取り扱い商品の一覧
- 両一覧に `全選択` `全解除` を配置
- 明細列: `選択` `JAN` `商品名` `規格` `基本` `現数` `推奨` `注文数`
- `注文数` は数値入力可能で、発注書作成時は推奨値ではなく注文数を採用
- 発注一覧のステータスはクリックで `発注済` に更新可能
- 発注書PDFは明細に `JAN画像（GS1データバー限定型）` を表示

## 6. マスタ
- カテゴリ: `/masters/categories`
- 単位: `/masters/units`
- 単位一覧はヘッダーソート対応（ID、単位名、`sortBy`/`sortDir`）
- 棚番: `/masters/shelves`
- カテゴリ/単位/棚番の一覧コマンドは `全選択` `解除` `削除`
- カテゴリ/単位/棚番の行単位の削除ボタンは表示しない

## 7. 棚卸
- 画面: `/stocktaking`, `/stocktaking/{id}`, `/stocktaking/{id}/print`, `/stocktaking/{id}/csv`
- 作業表作成のタイプ選択: `ALL` / `カテゴリ` / `棚番`
- 作業表作成コマンド: `PDF印刷` / `CSV出力`
- タイプ別絞り込み:
  - `カテゴリ`: カテゴリチェックで複数選択可能
  - `棚番`: 棚番先頭文字チェックで複数選択可能
- タイプ別表示列:
  - `ALL`: `JAN` `JAN画像` `商品名` `規格` `単位` `論理` `実数` `差異`
  - `カテゴリ`: `カテゴリ` `JAN` `JAN画像` `商品名` `規格` `単位` `論理` `実数` `差異`
  - `棚番`: `棚番` `JAN` `JAN画像` `商品名` `規格` `単位` `論理` `実数` `差異`
- `/stocktaking/{id}` は `棚卸結果入力` 画面
  - 実数を一覧で直接入力可能
  - 入力時に差異（`実数 - 論理`）を即時計算表示
  - `確定` で棚卸明細と在庫数（`inventory_balances.current_qty`）へ反映
  - CSV入力（`jan_code,counted_qty`）にも対応
- `JAN画像` は GS1データバー限定型で表示

## 8. ユーザー管理
- URL: `/admin/users`
- 有効/無効切替、パスワード変更/初期化、削除
- CSV: `/admin/users/export`, `/admin/users/import`
- 起動時に `data/users-export.csv` が存在する場合は自動取り込み

## 9. CSV一括画面
- URL: `/csv`
- 対象: products, suppliers, categories, units, shelves, users
- 一括 import/export を同一画面で実行
- export は `data/*.csv` に出力（UTF-8 BOM）
- 出力先ファイルが他プロセスでロック中の場合、`*-yyyyMMdd-HHmmss.csv` の別名で退避出力
- 一括 import の実行順は `suppliers -> categories -> shelves -> units -> products`
- 起動時/ログイン時の自動取り込みでは、存在するCSVのみ対象として実行する（不足ファイルはスキップ）

## 10. 商品CSVインポート制約
- 商品CSVはヘッダー付き（`jan_code,...`）を必須とする
- 必須ヘッダー: `jan_code`, `product_name`, `spec`, `category_id`, `shelf_location_id`, `stock_unit`, `supplier_id`, `order_unit`
- マスタ参照値（カテゴリID/棚ID/仕入先ID/単位名）の存在チェックを行い、不整合時は行番号付きエラーを返す

## 11. ID採番同期
- 起動時: 主要テーブルのIDシーケンスを `MAX(id)+1` へ同期
- インポート時: 対象テーブルのIDシーケンスを `MAX(id)+1` へ同期

## 12. テーマ切替
- CSSカスタムプロパティでライト/ダークテーマを管理
- トグルボタン（Material Icons: `dark_mode` / `light_mode`）で切替
- `prefers-color-scheme` に自動対応
- `head` 内インラインスクリプトで `data-theme` を先行適用（FOUC防止）
- ライトテーマ背景はブルー系グラデーション（左上が濃く、右下が薄い）
- H2 連携はメモリDB、CSV 自動同期、スナップショット保存を前提とする
