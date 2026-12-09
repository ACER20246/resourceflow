import type { RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      icon: 'lucide:calendar-clock',
      order: 3,
      title: '候补预约记录',
    },
    name: 'ReservationModule',
    path: '/reservation',
    redirect: '/reservation/list',
    children: [
      {
        name: 'ReservationList',
        path: 'list',
        component: () => import('#/views/reservation/list/index.vue'),
        meta: {
          icon: 'lucide:clipboard-list',
          title: '预约',
        },
      },
      {
        name: 'ReservationWaitlist',
        path: 'waitlist',
        component: () => import('#/views/reservation/waitlist/index.vue'),
        meta: {
          icon: 'lucide:list-ordered',
          title: '候补',
        },
      },
    ],
  },
];

export default routes;
