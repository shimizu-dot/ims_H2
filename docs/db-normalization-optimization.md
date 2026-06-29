# DB正規化・最適化 実施メモ

最終更新: 2026-05-10


## 1. 今回実施した最適化（起動時自動適用）
- 実装: `DatabaseSchemaOptimizer`（`src/main/java/com/example/IMS/config/DatabaseSchemaOptimizer.java`）
- 目的: 既存データを壊さず、即効性のある整合性/性能改善を適用

### 1.1 列補完
- `products.discontinued` を自動追加（未存在時）

### 1.2 インデックス追加
- `products(deleted, discontinued)`
- `products(jan_code)`
- `products(product_name)`
- `stock_movements(occurred_at)`
- `stock_movements(product_id)`
- `stock_movements(movement_type)`
- `orders(order_date)`
- `orders(status)`
- `orders(supplier_id)`
- `order_lines(order_id)`
- `order_lines(product_id)`
- `product_suppliers(product_id)`
- `product_suppliers(supplier_id)`
- `expiry_checks(checked, expiry_date)`
- `expiry_checks(product_id)`

### 1.3 一意制約追加
- `product_suppliers(product_id, supplier_id)`
- `product_tags(product_id, tag_id)`
- `stocktake_lines(stocktake_id, product_id)`

### 1.4 外部キー追加（可能な範囲）
- `inventory_balances.product_id -> products.id`
- `stock_movements.product_id -> products.id`
- `product_suppliers.product_id -> products.id`
- `product_suppliers.supplier_id -> suppliers.id`
- `order_lines.order_id -> orders.id`
- `order_lines.product_id -> products.id`
- `expiry_checks.product_id -> products.id`

注: 既存データに不整合がある場合は、起動失敗を避けるため該当DDLをスキップ（ログ出力）します。

## 2. 正規化観点の確認結果（要改善候補）

### 2.1 重複保持されている可能性が高い項目
- `products.purchase_price / order_unit / unit_conversion_factor`
- `product_suppliers.purchase_price / order_unit / unit_conversion_factor`

現状は商品テーブルと商品-仕入先中間テーブルの両方に類似属性があり、更新不整合が起きやすい構成です。

### 2.2 次フェーズの推奨方針
1. 価格・発注単位・換算係数の正規管理先を `product_suppliers` に統一
2. `products` 側の重複列は段階的に参照停止
3. アプリ層の参照を移行後、最終的に `products` 側重複列を削除
4. 既存データ移行スクリプトと回帰テストをセットで実施

## 3. 運用上の注意
- 起動時にDDLが走るため、初回起動ログで `Schema optimize skipped` の有無を確認してください。
- スキップが出る場合は、既存データ整合（孤児レコード）を先に解消するとFK制約を有効化できます。

