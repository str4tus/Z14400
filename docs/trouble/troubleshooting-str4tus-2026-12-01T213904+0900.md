# デバッグ記録: Issue #37 AC3 の同一セッション検証

## 再現条件

Issue #37 のAC3では、ログアウト後に「同じセッション」で保護された `/home` へGETリクエストを送る条件になっている。既存の `UserLogoutTests` はログアウト後の `/home` リクエストを `mockMvc.perform(get("/home"))` としており、ログアウト前のセッションを引き継いでいなかった。

## 原因

ログアウト後の `/home` リクエストに `.session(session)` が指定されていなかったため、テストは同一セッションでのアクセス条件を再現していなかった。

## 修正

`UserLogoutTests` のAC3テストにて、`get("/home")` を `get("/home").session(session)` に変更し、ログアウト前に取得したセッションをリクエストへ渡すようにした。

## 再発防止テスト

- `./gradlew test --tests oit.is.team8.z14400.UserLogoutTests`: 成功（3件、失敗0件）。
- `./gradlew test`: 成功（51件、失敗0件、スキップ0件）。
- 両実行でByte BuddyキャッシュJARに関するエラー表示があったが、Gradleのテストタスクは正常終了した。
- `git diff --check`: 成功。
