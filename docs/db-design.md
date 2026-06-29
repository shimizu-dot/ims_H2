# DB設計（IMS）

最終更新: 2026-05-10


## 1. DBMS
- H2 Database
- 文字コード: UTF-8

## 2. 主要テーブル
- users
- products
- suppliers
- categories
- unit_settings
- shelf_locations
- product_suppliers
- inventory_balances
- stock_movements
- orders / order_lines

## 2.1 ER図
```mermaid
erDiagram
    USERS {
      bigint id PK
      varchar user_code
      varchar role
      boolean active
    }

    CATEGORIES {
      bigint id PK
      varchar category_name
      boolean deleted
    }

    UNIT_SETTINGS {
      bigint id PK
      varchar unit_name
      boolean deleted
    }

    SUPPLIERS {
      bigint id PK
      varchar name
      varchar phone
      varchar email
      boolean deleted
    }

    SHELF_LOCATIONS {
      bigint id PK
      varchar shelf_name
      int shelf_number
    }

    PRODUCTS {
      bigint id PK
      varchar product_code
      varchar jan_code
      varchar product_name
      bigint category_id FK
      bigint shelf_location_id FK
      decimal purchase_price
      decimal selling_price
      int base_stock_qty
      varchar stock_unit
      varchar order_unit
      int unit_conversion_factor
      boolean deleted
    }

    PRODUCT_SUPPLIERS {
      bigint id PK
      bigint product_id FK
      bigint supplier_id FK
      decimal purchase_price
      varchar order_unit
      int unit_conversion_factor
      boolean primary_supplier
    }

    INVENTORY_BALANCES {
      bigint id PK
      bigint product_id FK
      int current_qty
      int base_stock_qty
    }

    STOCK_MOVEMENTS {
      bigint id PK
      bigint product_id FK
      varchar movement_type
      int quantity
      datetime occurred_at
      varchar reason
      varchar note
    }

    ORDERS {
      bigint id PK
      varchar order_no
      date order_date
      bigint supplier_id FK
      varchar status
    }

    ORDER_LINES {
      bigint id PK
      bigint order_id FK
      bigint product_id FK
      int order_qty_box
      decimal unit_price
      decimal line_amount
      int converted_qty_piece
    }

    CATEGORIES ||--o{ PRODUCTS : has
    SHELF_LOCATIONS ||--o{ PRODUCTS : stores
    PRODUCTS ||--o{ PRODUCT_SUPPLIERS : linked
    SUPPLIERS ||--o{ PRODUCT_SUPPLIERS : linked
    PRODUCTS ||--o{ INVENTORY_BALANCES : summarized
    PRODUCTS ||--o{ STOCK_MOVEMENTS : moved
    SUPPLIERS ||--o{ ORDERS : receives
    ORDERS ||--o{ ORDER_LINES : has
    PRODUCTS ||--o{ ORDER_LINES : ordered
```

## 3. 補足
- `products.jan_code` は一意制約あり
- `shelf_locations` は `shelf_name + shelf_number` 一意
- 在庫集計は `inventory_balances`、履歴は `stock_movements`
- 起動時およびインポート時に、主要テーブルのIDシーケンスを `MAX(id)+1` へ同期
- 起動時に `data/users-export.csv` を取り込み、ユーザー情報を初期化
- ログイン後に `data/*-export.csv` から全対象データを取り込み
- ログアウト時に全対象データを `data/*-export.csv` へ出力

## 4. 代表カラム
- users: `user_code`, `password_hash`, `role`, `active`
- products: `product_code`, `jan_code`, `product_name`, `purchase_price`, `selling_price`, `base_stock_qty`
- suppliers: `name`, `phone`, `address`, `email`
- shelf_locations: `shelf_name`, `shelf_number`
