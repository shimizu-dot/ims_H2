# API設計（Webエンドポイント）

最終更新: 2026-05-10

## 1. 認証
- `POST /login`
- `POST /logout`
- `POST /login` 成功時、サーバー内部で `data/*-export.csv` から全対象を自動インポート
- `POST /logout` 実行時、サーバー内部で全対象を `data/*-export.csv` へ自動エクスポート
- これらの処理は H2 メモリDB上のデータ同期として動作する

## 2. 商品
- `GET /products`（query: `page`, `size`, `sortBy`, `sortDir`）
- `GET /products/new`
- `POST /products`
- `GET /products/{id}/edit`
- `POST /products/{id}`
- `GET /products/search`
- `GET /products/export`
- `POST /products/import`

## 3. 仕入先
- `GET /suppliers`（query: `page`, `size`, `sortBy`, `sortDir`）
- `GET /suppliers/new`
- `POST /suppliers`
- `GET /suppliers/{id}/edit`
- `POST /suppliers/{id}`
- `GET /suppliers/export`
- `POST /suppliers/import`

## 4. 在庫/発注/予測
- `GET /stock/inbound`（`/stock` へリダイレクト）
- `GET /stock/outbound`（`/stock` へリダイレクト）
- `GET /stock`（query: `date`, `supplierId`, `mode`, `historyPage`, `historySize`）
- `POST /stock`
- `POST /stock/bulk`
- `POST /stock/undo`
- `POST /stock/history/delete-selected`
- `GET /stock/export/pdf`
- `GET /stock/product`
- `GET|POST /orders/new`
- `POST /orders`（body: `supplierId`, `orderDate`, `productIds[]`, `orderQty_<productId>`）
- `GET /orders`
- `GET /orders/{id}/pdf`
- `POST /orders/{id}/issue`
- `GET /forecast`

## 5. マスタ/管理
- `GET|POST /masters/categories`
- `GET|POST /masters/units`（GET query: `sortBy`, `sortDir`）
- `GET|POST /masters/shelves`
- `GET|POST /admin/users`

## 6. CSV一括
- `GET /csv`
- `POST /csv/import/bulk`
- `POST /csv/export/bulk`

### 6.1 ソート関連パラメータ（`GET /products`）
- `sortBy`: `jan` | `productName` | `currentQty`
- `sortDir`: `asc` | `desc`

### 6.2 ソート関連パラメータ（`GET /suppliers`）
- `sortBy`: `id` | `name`
- `sortDir`: `asc` | `desc`

### 6.3 ソート関連パラメータ（`GET /masters/units`）
- `sortBy`: `id` | `unitName`
- `sortDir`: `asc` | `desc`

### 6.4 入出庫登録パラメータ（`POST /stock`）
- `movementType`: `INBOUND` | `OUTBOUND` | `ADJUST`
- `quantity`:
  - `INBOUND`/`OUTBOUND`: 1以上
  - `ADJUST`: 負数可（現在在庫への差分加算）

### 6.5 一括入出庫登録パラメータ（`POST /stock/bulk`）
- `supplierId`: 仕入先ID
- `movementType`: `INBOUND` | `OUTBOUND` | `ADJUST`
- `occurredAt`: 対象日付
- `reason`, `note`
- `productIds[]`: 対象商品ID
- `qty_<productId>`: 商品ごとの数量

### 6.6 履歴UNDO（`POST /stock/undo`）
- `movementId`: 対象履歴ID
- 制約: 当日の履歴のみ実行可

### 6.7 履歴PDF出力（`GET /stock/export/pdf`）
- query: `date`
- 指定日付の在庫履歴をPDF表示/出力

### 6.8 履歴一括削除（`POST /stock/history/delete-selected`）
- `ids[]`: 削除対象履歴ID
- `date`, `mode`, `supplierId`, `historyPage`, `historySize`
- 挙動: 履歴データのみ削除（在庫数は巻き戻さない）

### 6.9 CSVエクスポート時の出力挙動
- 通常: `data/<target>-export.csv` を上書き
- ロック発生時: `data/<target>-export-yyyyMMdd-HHmmss.csv` へ出力

### 6.10 CSVインポート順序/制約
- 一括 import の実行順: `suppliers -> categories -> shelves -> units -> products`
- 商品CSVはヘッダー付き（最新エクスポート形式）を必須とする
- 商品インポート時に参照マスタ整合性チェックを実施する
- 起動時は `users-export.csv` を優先して自動取り込みする
- 起動・終了時の DB 永続化は H2 スナップショット（`data/tmp/h2-backup.sql`）を前提とする
