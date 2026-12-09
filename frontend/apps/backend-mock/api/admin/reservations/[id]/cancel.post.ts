import { defineEventHandler, getRouterParam, setResponseStatus } from 'h3';
import { mockReservations } from '~/utils/study-room-data';
import { useResponseError, useResponseSuccess } from '~/utils/response';

export default defineEventHandler((event) => {
  const idStr = getRouterParam(event, 'id');
  const reservationId = Number(idStr);

  const item = mockReservations.find((r) => r.reservationId === reservationId);
  if (!item) {
    setResponseStatus(event, 404);
    return useResponseError('Reservation not found');
  }

  item.status = 'CANCELLED';
  item.cancelledAt = new Date().toISOString();
  item.canCheckIn = false;

  return useResponseSuccess(item);
});
