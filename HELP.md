# IMS

IMS は H2 Database 前提の Spring Boot アプリケーションです。

## 起動

- アプリは `src/main/resources/application.properties` の H2 設定で起動します。
- H2 Console は `/h2-console` で利用できます。
- `spring.docker.compose.enabled=false` のため、Docker Compose は使いません。

## データ

- DB はメモリ上の H2 を使用します。
- 起動時に `data/users-export.csv` を取り込み、終了時には H2 スナップショットを `data/tmp/h2-backup.sql` に保存します。
- ログイン後/ログアウト時の CSV 入出力も H2 前提で動作します。

## 補足

- 主要テーブルや制約は Hibernate と起動時の補正処理で H2 向けに整えています。
- 詳細な DB 設計は [docs/db-design.md](/Users/academia/src/ims_H2/docs/db-design.md) を参照してください。
