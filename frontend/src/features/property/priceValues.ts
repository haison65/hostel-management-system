import { z } from 'zod';
import { asText, date, unitPrice } from '../../lib/fields';
import { parseNumber } from '../../lib/format';
import type { Price, Tier } from './properties';

/** What is in the inputs. The tiers stay there while a single price is chosen, and the reverse. */
const inputs = z.object({
  effectiveFrom: z.string(),
  model: z.enum(['FLAT', 'TIERED']),
  unitPrice: z.string(),
  tiers: z.array(z.object({ upTo: z.string(), price: z.string() })),
});

export type PriceValues = z.input<typeof inputs>;

const tiers = z
  .array(z.object({ upTo: z.string(), price: unitPrice }))
  .transform((rows, context) => {
    let previous = 0;
    return rows.map(({ upTo, price }, index): Tier => {
      // The last tier has no limit
      if (index === rows.length - 1) return { upTo: null, price };
      const limit = parseNumber(upTo);
      if (limit === null || limit <= previous) {
        context.addIssue({
          code: 'custom',
          path: [index, 'upTo'],
          message: limit === null ? 'Nhập số kWh' : 'Phải lớn hơn bậc trước',
        });
      }
      previous = limit ?? previous;
      return { upTo: limit, price };
    });
  });

/** Only what belongs to the chosen model is checked and sent. */
const price = z.discriminatedUnion('model', [
  z.object({ effectiveFrom: date, model: z.literal('FLAT'), unitPrice }),
  z.object({ effectiveFrom: date, model: z.literal('TIERED'), tiers }),
]);

export const priceSchema = inputs.pipe(
  // Each model takes all inputs and drops those of the other one
  price as unknown as z.ZodType<z.output<typeof price>, PriceValues>,
);

/** The government price from 1 November 2026, before tax (SRS appendix E). */
const GOVERNMENT_TIERS: Tier[] = [
  { upTo: 100, price: 1901 },
  { upTo: 200, price: 2289 },
  { upTo: 400, price: 2894 },
  { upTo: 700, price: 3456 },
  { upTo: null, price: 3844 },
];

export const priceValues = (effectiveFrom: string, stored?: Price): PriceValues => ({
  effectiveFrom: stored?.effectiveFrom ?? effectiveFrom,
  model: stored?.model ?? 'FLAT',
  unitPrice: asText(stored?.unitPrice ?? null),
  tiers: (stored?.tiers ?? GOVERNMENT_TIERS).map((tier) => ({
    upTo: asText(tier.upTo),
    price: asText(tier.price),
  })),
});
