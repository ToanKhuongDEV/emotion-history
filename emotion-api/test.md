# 📓 Nhật ký mẫu — Test 6 trạng thái cảm xúc

> Dùng để test chức năng **Phân tích bằng AI** trong app EmotionDiary.  
> Copy từng đoạn vào ô nhật ký → nhấn **Phân tích bằng AI** → kiểm tra mood trả về.
>
> **v3** — 3 test case mỗi mood, từ nhẹ đến rõ ràng.

---

## 😄 VUI — Vui vẻ / Hạnh phúc

### VUI-1 · Nhẹ
```
Hôm nay trời đẹp, đi làm mà tự nhiên thấy vui. Cà phê buổi sáng ngon hơn mọi hôm, đồng nghiệp hay cười đùa. Không có chuyện gì đặc biệt nhưng cả ngày cứ cảm thấy thoải mái và nhẹ nhàng.
```
**Kỳ vọng:** `mood = VUI`, `score > 0.2`

---

### VUI-2 · Rõ ràng
```
Chiều nay nhận kết quả thi, điểm cao hơn kỳ vọng. Cả người cứ phấn khích không ngồi yên được, nhắn tin khoe bạn bè liên tục, họ đều chúc mừng. Tối mẹ nấu món yêu thích để ăn mừng. Hạnh phúc thật sự!
```
**Kỳ vọng:** `mood = VUI`, `score > 0.4`

---

### VUI-3 · Cường độ cao
```
Hôm nay vui quá trời! Mình đậu phỏng vấn vào công ty mơ ước, lương cao hơn kỳ vọng đến 30%. Cả ngày cứ cười toe miết, đồng nghiệp cũ nhắn chúc mừng liên tục. Tối cả gia đình ra ngoài ăn để ăn mừng, mẹ khóc vì hạnh phúc, ba cứ vỗ vai khen. Đây là một trong những ngày hạnh phúc nhất cuộc đời mình!
```
**Kỳ vọng:** `mood = VUI`, `score > 0.5`

---

## 😢 BUON — Buồn bã / Chán nản

### BUON-1 · Nhẹ
```
Bạn thân chuyển thành phố khác làm việc. Hôm nay tiễn nó ở bến xe, về nhà thấy trống vắng hơn bình thường. Không có gì đau lòng ghê gớm, chỉ là buồn buồn, nhớ những buổi cà phê chiều hai đứa hay ngồi.
```
**Kỳ vọng:** `mood = BUON`, `score < -0.2`

---

### BUON-2 · Rõ ràng
```
Bị trượt học bổng sau bao nhiêu tháng cố gắng viết hồ sơ. Ngồi đọc email thông báo mà tay run, mắt cay. Buồn không phải vì tiền mà vì cảm giác cố hết sức rồi vẫn không đủ. Tối không muốn ăn, không muốn nói chuyện với ai.
```
**Kỳ vọng:** `mood = BUON`, `score < -0.4`

---

### BUON-3 · Cường độ cao
```
Mình vừa hay tin ông nội mất sáng sớm hôm nay. Ngồi trong góc phòng khóc mãi không thôi, lòng trống rỗng và đau thắt. Ông là người thân nhất, người hay kể chuyện cho mình nghe mỗi tối hè. Giờ ông đi rồi, mình không biết phải làm gì nữa. Buồn không tả được thành lời.
```
**Kỳ vọng:** `mood = BUON`, `score < -0.5`

---

## 😡 TUC_GIAN — Tức giận / Khó chịu

### TUC_GIAN-1 · Nhẹ
```
Hôm nay bị kẹt xe gần một tiếng vì có người đậu xe chắn ngang đường hẻm. Bực bội lắm, còi inh ỏi mà họ vẫn không ra. Đến chỗ làm muộn, bị sếp nhìn mặt khó chịu. Cả buổi sáng tâm trạng không tốt vì chuyện vặt đó.
```
**Kỳ vọng:** `mood = TUC_GIAN`, `score < -0.2`

---

### TUC_GIAN-2 · Rõ ràng
```
Bạn cùng phòng xài đồ của mình mà không xin phép, lần này không phải lần đầu. Nói nhẹ thì cười trừ, không có vẻ thay đổi. Tức lắm nhưng không muốn gây chiến, chỉ ngồi trong phòng nghiến răng. Cảm giác bị coi thường, bực bội cả ngày không tan.
```
**Kỳ vọng:** `mood = TUC_GIAN`, `score < -0.3`

---

### TUC_GIAN-3 · Cường độ cao
```
Tức sôi máu! Thằng bạn cùng nhóm không làm gì suốt cả học kỳ, đến lúc nộp báo cáo lại đứng tên đồng tác giả đầu tiên. Mình phản đối thì bị cả nhóm bảo thôi cho qua. Không thể chấp nhận được! Về nhà vẫn tức, đập bàn mấy lần, không ăn được cơm vì vẫn còn bực bội. Quá đáng và bất công!
```
**Kỳ vọng:** `mood = TUC_GIAN`, `score < -0.3`

---

## 😰 SO_HAI — Sợ hãi / Lo lắng

### SO_HAI-1 · Nhẹ
```
Ngày mai phải lên thuyết trình trước cả lớp lần đầu tiên. Lo lắng suốt tối, cứ nghĩ lỡ quên bài, lỡ run tay thì sao. Không ngủ được sớm, cứ nằm lật qua lật lại ôn lại từng slide trong đầu.
```
**Kỳ vọng:** `mood = SO_HAI`, `score < -0.2`

---

### SO_HAI-2 · Rõ ràng
```
Đêm qua nghe tiếng động lạ trong nhà khi ở một mình. Tim đập nhanh, người toát mồ hôi, không dám ra khỏi phòng. Ngồi co ro trong góc giường, tay cầm điện thoại sẵn sàng gọi. Mãi đến sáng mới biết là con mèo hàng xóm chui vào. Vẫn còn sợ chưa hết.
```
**Kỳ vọng:** `mood = SO_HAI`, `score < -0.3`

---

### SO_HAI-3 · Cường độ cao
```
Mình sợ thật sự rồi. Hôm qua đi về khuya bị một người lạ đi theo từ đầu hẻm, tim đập loạn, chân run không bước được. Phải chạy vào tiệm tạp hoá đứng núp mãi mới dám về. Tối nay không dám tắt đèn, cứ giật mình mỗi khi nghe tiếng động bên ngoài. Cảm giác kinh hãi đó ám ảnh mình cả đêm, không ngủ được.
```
**Kỳ vọng:** `mood = SO_HAI`, `score < -0.3`

---

## 😐 BINH_THUONG — Bình thường / Trung tính

### BINH_THUONG-1 · Liệt kê hành động
```
Thứ Ba tuần này. Sáng thức dậy lúc 6:30, đánh răng rửa mặt rồi đi làm. Công việc hôm nay gồm xử lý ba ticket tồn đọng và tham gia một buổi họp ngắn về sprint mới. Trưa ăn cơm văn phòng, chiều gửi báo cáo tuần. Tan làm ghé cửa hàng mua dầu gội và sữa. Về nhà xem một tập phim rồi ngủ. Không có gì đặc biệt.
```
**Kỳ vọng:** `mood = BINH_THUONG`, `score` gần 0 (-0.2 → 0.2)

---

### BINH_THUONG-2 · Ghi chép khô
```
Thứ Tư. Họp lúc 9h về dự án mới, ghi chú xong lưu lại. Ăn trưa một mình vì mọi người bận. Chiều fix hai bug nhỏ, commit và tạo pull request. 18h tan làm, đi bộ ra bến xe. Tối nấu mì, ăn xong rửa chén, đọc sách một lúc rồi ngủ.
```
**Kỳ vọng:** `mood = BINH_THUONG`, `score` gần 0 (-0.2 → 0.2)

---

### BINH_THUONG-3 · Mô tả sinh hoạt
```
Cuối tuần ở nhà. Sáng dậy muộn, pha cà phê uống. Dọn phòng một lúc rồi đi chợ mua đồ ăn cho tuần tới. Chiều ngủ trưa, tối gọi điện hỏi thăm gia đình. Không đi đâu xa, không làm gì đặc biệt, ngày cứ trôi qua yên tĩnh như vậy.
```
**Kỳ vọng:** `mood = BINH_THUONG`, `score` gần 0 (-0.2 → 0.2)

---

## 🌀 KHAC — Cảm xúc hỗn hợp / Khó xác định

### KHAC-1 · Vui lẫn lo
```
Hôm nay nhận tin được nhận vào chương trình thực tập mơ ước, vừa mừng vừa lo. Mừng vì cuối cùng cũng được chọn sau bao lần thất bại. Lo vì chưa biết mình có đủ năng lực không, sợ làm không được. Cảm xúc lẫn lộn, không biết nên cười hay nên thở dài.
```
**Kỳ vọng:** `mood = KHAC`, `score` gần 0 hoặc nhẹ dương

---

### KHAC-2 · Buồn lẫn nhẹ nhõm
```
Hôm nay cuối cùng cũng chia tay mối quan hệ kéo dài ba năm. Không phải cãi nhau, chỉ là cả hai lặng lẽ đồng ý rằng không còn phù hợp nữa. Buồn, nhưng cũng có gì đó nhẹ nhõm. Không rõ mình đang cảm xúc gì — không phải hoàn toàn đau, cũng không phải ổn hẳn.
```
**Kỳ vọng:** `mood = KHAC`, `score` gần 0 hoặc nhẹ âm

---

### KHAC-3 · Cổ điển — đám cưới người yêu cũ
```
Hôm nay nhận được thư mời dự đám cưới của người yêu cũ. Không biết mình đang cảm thấy gì — có chút vui cho họ, nhưng cũng có gì đó cay đắng len lỏi vào. Không hẳn là buồn, không hẳn là tức, chỉ là một cảm giác kỳ lạ khó đặt tên. Ngồi cầm tấm thiệp mãi mà vẫn chưa quyết định có đi hay không. Lộn xộn lắm.
```
**Kỳ vọng:** `mood = KHAC`, `score` gần 0 hoặc nhẹ âm

---

## 🧪 Edge Cases — Trường hợp ranh giới

### EDGE-1 · Trung tính giả vui (PhoBERT bias test)
```
Sáng nay pha được tách cà phê ưng ý. Ngồi đọc sách một lúc, mọi thứ yên tĩnh. Buổi chiều đi dạo công viên gần nhà. Không có chuyện gì xảy ra, không gặp ai quen.
```
**Kỳ vọng:** `mood = BINH_THUONG` *(PhoBERT thường gán Enjoyment ≈ 1.0 cho text này — rule `suspiciously_clean_positive` cần kick in)*

---

### EDGE-2 · Vừa sợ vừa hứng khởi
```
Ngày mai bắt đầu chuyến leo núi một mình lần đầu tiên. Vừa sợ vừa hồi hộp, không ngủ được. Kiểm tra đồ đạc ba lần rồi vẫn thấy lo. Nhưng cũng có phần nào đó trong người rất muốn thử thách bản thân.
```
**Kỳ vọng:** `mood = KHAC` *(mixed: fear + anticipation)*

---

### EDGE-3 · Tức giận + chút mệt mỏi
```
Dự án bị cancel sau hai tháng làm. Tức vì lãng phí công sức, mệt vì phải bắt đầu lại từ đầu. Không biết mình đang tức hay chán hơn. Cảm giác kiệt sức và bực bội cùng lúc.
```
**Kỳ vọng:** `mood = TUC_GIAN` hoặc `KHAC` *(acceptable cả hai)*

---

## 📊 Bảng tổng hợp kỳ vọng

| Case | Mood kỳ vọng | Score kỳ vọng | Ghi chú |
|------|-------------|--------------|---------|
| VUI-1 | VUI | > 0.2 | Vui nhẹ, không từ tiêu cực |
| VUI-2 | VUI | > 0.4 | Vui rõ ràng |
| VUI-3 | VUI | > 0.5 | Vui cực cao |
| BUON-1 | BUON | < -0.2 | Buồn nhẹ |
| BUON-2 | BUON | < -0.4 | Buồn rõ |
| BUON-3 | BUON | < -0.5 | Buồn cực cao |
| TUC_GIAN-1 | TUC_GIAN | < -0.2 | Tức nhẹ |
| TUC_GIAN-2 | TUC_GIAN | < -0.3 | Tức rõ |
| TUC_GIAN-3 | TUC_GIAN | < -0.3 | Tức cực |
| SO_HAI-1 | SO_HAI | < -0.2 | Lo nhẹ |
| SO_HAI-2 | SO_HAI | < -0.3 | Sợ rõ |
| SO_HAI-3 | SO_HAI | < -0.3 | Sợ cực |
| BINH_THUONG-1 | BINH_THUONG | -0.2 → 0.2 | Hành động, không tính từ cảm xúc |
| BINH_THUONG-2 | BINH_THUONG | -0.2 → 0.2 | Ghi chép kỹ thuật khô |
| BINH_THUONG-3 | BINH_THUONG | -0.2 → 0.2 | Sinh hoạt bình thường |
| KHAC-1 | KHAC | -0.1 → 0.2 | Vui lẫn lo |
| KHAC-2 | KHAC | -0.2 → 0.1 | Buồn lẫn nhẹ nhõm |
| KHAC-3 | KHAC | gần 0 | Đám cưới người yêu cũ |
| EDGE-1 | BINH_THUONG | -0.1 → 0.1 | PhoBERT bias test |
| EDGE-2 | KHAC | gần 0 | Sợ + hứng khởi |
| EDGE-3 | TUC_GIAN / KHAC | < -0.1 | Acceptable cả hai |
