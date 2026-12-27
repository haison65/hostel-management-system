/** Stands next to the button of a form that stays open after saving. */
export function Saved({ when }: { when: boolean }) {
  return (
    <p role="status" className="text-green-800">
      {when && 'Đã lưu'}
    </p>
  );
}
