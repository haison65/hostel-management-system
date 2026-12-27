import { Page } from '../../components/Page';
import { TextLink } from '../../components/TextLink';

/** The order in which a new owner sets things up. P8 puts the dashboard here (FR-RPT-01). */
export function OwnerHomePage() {
  return (
    <Page title="Quản lý phòng trọ">
      <p>Làm lần lượt các bước sau để bắt đầu:</p>
      <ol className="flex list-decimal flex-col gap-2 pl-6">
        <li>
          <TextLink to="/bank-accounts">Thêm tài khoản ngân hàng</TextLink> và cấu hình SePay để
          nhận tiền trọ.
        </li>
        <li>
          <TextLink to="/properties">Thêm nhà trọ</TextLink>, các phòng, dịch vụ và đơn giá.
        </li>
        <li>
          <TextLink to="/tenants">Thêm người thuê</TextLink> và gửi lời mời xem hóa đơn.
        </li>
      </ol>
      <p>Phần hợp đồng, chỉ số điện nước và hóa đơn đang được xây dựng.</p>
    </Page>
  );
}
