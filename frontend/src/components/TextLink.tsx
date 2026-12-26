import { Link, type LinkProps } from 'react-router';

export function TextLink(link: LinkProps) {
  return (
    <Link
      className="inline-block py-2 text-teal-800 underline focus-visible:outline-2 focus-visible:outline-teal-700"
      {...link}
    />
  );
}
