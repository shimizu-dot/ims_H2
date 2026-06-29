# IMS

在庫管理システムです。Spring Boot + Thymeleaf + H2 Database 前提で動作します。

## 概要

- 商品、仕入先、カテゴリ、単位、棚番、ユーザーの管理
- 在庫の入庫、出庫、調整
- 発注、棚卸、CSV インポート / エクスポート
- H2 メモリDBを前提に、起動時・ログイン時に CSV を自動反映

## 開発環境

- Java 21
- Maven
- H2 Database

## 起動方法

```bash
mvn spring-boot:run
```

起動後、ブラウザで次にアクセスします。

- アプリ: `http://localhost:8080`
- H2 Console: `http://localhost:8080/h2-console`

## H2 前提の運用

- DB は `jdbc:h2:mem:imsdb` を使用します
- 終了時に `data/tmp/h2-backup.sql` へスナップショットを保存します
- CSV の入出力は `data/*-export.csv` を基準に運用します

## ドキュメント

- [要件定義](docs/requirements.md)
- [機能仕様](docs/functional-spec.md)
- [画面設計](docs/screen-design.md)
- [API設計](docs/api-design.md)
- [DB設計](docs/db-design.md)
- [テスト仕様](docs/test-spec.md)
- [ユーザーマニュアル](docs/user-manual.md)
- [管理者向けマニュアル](docs/manual-admin.md)
- [現場担当向けマニュアル](docs/manual-operator.md)

## 補足

- CSV 取り込みは、行単位のエラーを警告表示して処理を継続する設計です
- 商品 CSV は、仕入先・カテゴリ・単位・棚番のマスタ整備後に取り込んでください
