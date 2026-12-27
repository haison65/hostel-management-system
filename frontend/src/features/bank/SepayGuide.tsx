/** SRS 8.3 */
export function SepayGuide() {
  return (
    <details className="rounded-lg border border-slate-300 bg-white p-4">
      <summary className="min-h-8 cursor-pointer font-medium">Cách cấu hình SePay</summary>
      <p className="mt-2">Làm một lần cho mỗi tài khoản ngân hàng.</p>
      <ol className="mt-2 flex list-decimal flex-col gap-2 pl-6">
        <li>
          Liên kết tài khoản ngân hàng trên SePay. Nên dùng tài khoản riêng cho tiền trọ, vì mọi
          khoản tiền vào đều được gửi sang hệ thống.
        </li>
        <li>
          Đặt cấu trúc mã thanh toán: tiền tố <strong>PT</strong>, hậu tố tối thiểu 8 và tối đa 8 ký
          tự, kiểu số nguyên.
        </li>
        <li>
          Tạo webhook với địa chỉ và khóa bí mật ở trang này: sự kiện tiền vào, nội dung JSON, xác
          thực HMAC-SHA256, bật tự gửi lại khi máy chủ lỗi.
        </li>
        <li>
          Tắt tùy chọn bỏ qua giao dịch thiếu mã thanh toán, để khoản chuyển quên ghi nội dung vẫn
          vào danh sách chưa khớp.
        </li>
        <li>
          Gửi thử từ SePay. Tải lại trang này, tài khoản phải hiện thời điểm nhận webhook gần nhất.
        </li>
      </ol>
    </details>
  );
}
