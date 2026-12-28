# Đo ban đầu

Fixture `tests/fixtures/running.json` là 121 điểm GPS giả lập cách nhau 1 giây, tổng 360 m, không phải trace thực địa. Replay kiểm tra tính lặp lại, không chứng minh sai số GPS ngoài trời.

```bash
source scripts/env.sh
cargo run --release --manifest-path core/Cargo.toml --example replay -- tests/fixtures/running.json
cargo run --release --manifest-path core/Cargo.toml -p kinetra-core --example gps_benchmark -- tests/fixtures/running.json
```

Đo ngày 28/12/2026 trên Linux host, release, schema v2, 2.420 mẫu, có giao dịch SQLite WAL/FULL: p50 **1,424 ms**, p95 **2,595 ms**, max **5,330 ms**. Chỉ dùng làm baseline; không suy ra hiệu năng điện thoại hoặc chi phí FFI.

Chưa có Macrobenchmark/Perfetto, đo pin, PSS, cold start hoặc độ chính xác ngoài trời. Các mục tiêu trong mục 6 của plan chưa được nghiệm thu. Trước M6 cần Criterion trên trace nhiều điều kiện, thiết bị tham chiếu và báo cáo p50/p95.
