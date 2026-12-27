import { Actions } from '../../components/Actions';
import { Badge } from '../../components/Badge';
import { Opener } from '../../components/Opener';
import { PagedList } from '../../components/PagedList';
import { formatMoney } from '../../lib/format';
import { roomsOf, type Property, type Room } from './properties';
import { EditRoomForm, NewRoomsForm } from './RoomForms';

const STATUS = {
  VACANT: { text: 'Trống', color: 'green' },
  PENDING: { text: 'Chờ nhận phòng', color: 'amber' },
  OCCUPIED: { text: 'Đang ở', color: 'blue' },
  MAINTENANCE: { text: 'Bảo trì', color: 'gray' },
} as const;

/** FR-PROP-02 */
export function RoomsTab({ property }: { property: Property }) {
  const path = roomsOf(property.id);
  const editable = !property.archivedAt;
  return (
    <>
      {editable && (
        <Opener label="Thêm phòng" variant="primary">
          {(close) => <NewRoomsForm path={path} onDone={close} />}
        </Opener>
      )}
      <PagedList<Room>
        path={path}
        size={100}
        empty="Chưa có phòng nào. Thêm từng phòng, hoặc thêm một lần cả dãy phòng cùng giá."
      >
        {(room) => (
          <>
            <div className="flex justify-between gap-2">
              <h2 className="text-lg font-semibold">{room.code}</h2>
              <Badge data-testid="status" color={STATUS[room.status].color}>
                {STATUS[room.status].text}
              </Badge>
            </div>
            <p>{formatMoney(room.baseRent)} mỗi tháng</p>
            <p className="text-slate-600">
              {room.floor !== null && `Tầng ${room.floor}, `}tối đa {room.maxOccupants} người
            </p>
            {room.note && <p className="text-slate-600">{room.note}</p>}
            {editable && (
              <Actions>
                <Opener label="Sửa" name={`Sửa phòng ${room.code}`}>
                  {(close) => <EditRoomForm path={path} room={room} onDone={close} />}
                </Opener>
              </Actions>
            )}
          </>
        )}
      </PagedList>
    </>
  );
}
