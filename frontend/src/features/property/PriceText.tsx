import { formatMoney, formatNumber } from '../../lib/format';
import type { Price } from './properties';

/** How much a price is, with the warning of BR-24 if there is one. */
export function PriceText({ price, unit }: { price: Price; unit: string }) {
  return (
    <div>
      {price.unitPrice !== null && (
        <p>
          {formatMoney(price.unitPrice)}/{unit}
        </p>
      )}
      {price.tiers && (
        <>
          <p>Bậc thang cho mỗi 4 người:</p>
          {price.tiers.map((tier, index) => (
            <p key={index}>
              {tier.upTo === null ? 'Phần còn lại' : `Đến ${formatNumber(tier.upTo)} ${unit}`}:{' '}
              {formatMoney(tier.price)}
            </p>
          ))}
        </>
      )}
      {price.warning && (
        <p className="mt-1 rounded-lg bg-amber-100 p-2 text-amber-900">{price.warning}</p>
      )}
    </div>
  );
}
