import { useQuery } from '@tanstack/react-query';
import { useState, type ReactNode } from 'react';
import { listQuery } from '../lib/lists';
import { Actions } from './Actions';
import { Button } from './Button';
import { Loaded } from './Loaded';

interface PagedListProps<Item> {
  path: string;
  size?: number;
  /** Shown instead of the list if there is nothing yet: what to do next. */
  empty: ReactNode;
  children: (item: Item) => ReactNode;
}

/** A list of the API, page by page. The children are the content of one entry. */
export function PagedList<Item extends { id: string }>(props: PagedListProps<Item>) {
  const { path, size = 20, empty, children } = props;
  const [page, setPage] = useState(0);
  const list = useQuery(listQuery<Item>(path, page, size));
  return (
    <Loaded query={list}>
      {({ items, total }) => {
        const pages = Math.ceil(total / size);
        if (total === 0) return <p className="text-slate-700">{empty}</p>;
        return (
          <>
            <ul className="flex flex-col gap-3">
              {items.map((item) => (
                <li
                  key={item.id}
                  className="flex flex-col gap-2 rounded-lg border border-slate-300 bg-white p-4 wrap-anywhere"
                >
                  {children(item)}
                </li>
              ))}
            </ul>
            {pages > 1 && (
              <Actions>
                <Button variant="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>
                  Trang trước
                </Button>
                <Button
                  variant="secondary"
                  disabled={page >= pages - 1}
                  onClick={() => setPage(page + 1)}
                >
                  Trang sau
                </Button>
                <p className="self-center">{`Trang ${page + 1} trên ${pages}`}</p>
              </Actions>
            )}
          </>
        );
      }}
    </Loaded>
  );
}
