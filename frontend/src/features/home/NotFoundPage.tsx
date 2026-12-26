import { Page } from '../../components/Page';
import { TextLink } from '../../components/TextLink';

export function NotFoundPage() {
  return (
    <Page title="Không tìm thấy trang">
      <p>
        <TextLink to="/">Về trang chính</TextLink>
      </p>
    </Page>
  );
}
