import { useState } from 'react';
import { Button } from '../../components/Button';

interface CopyLineProps {
  /** What it is, inside a sentence: "địa chỉ webhook". */
  name: string;
  value: string;
}

/** A value that has to be typed somewhere else, with a button that copies it. */
export function CopyLine({ name, value }: CopyLineProps) {
  const [result, setResult] = useState('');
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(value);
      setResult('Đã sao chép');
    } catch {
      // The browser offers the clipboard on HTTPS and localhost only, and may refuse it there too
      setResult('Trình duyệt không cho sao chép, hãy chọn và chép tay');
    }
  };
  return (
    <div className="flex flex-col gap-2 sm:flex-row sm:items-center">
      <code className="min-w-0 grow rounded bg-slate-100 p-2 text-sm break-all">{value}</code>
      <div className="shrink-0">
        <Button variant="secondary" onClick={() => void copy()}>
          Sao chép {name}
        </Button>
        <p role="status" className="text-sm">
          {result}
        </p>
      </div>
    </div>
  );
}
