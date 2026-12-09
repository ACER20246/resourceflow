import type { RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      hideChildrenInMenu: true,
      icon: 'lucide:door-open',
      order: 2,
      title: '研修空间',
    },
    name: 'RoomModule',
    path: '/room',
    redirect: '/room/browse',
    children: [
      {
        name: 'RoomBrowse',
        path: 'browse',
        component: () => import('#/views/room/browse/index.vue'),
        meta: {
          icon: 'lucide:door-open',
          title: '研修空间',
        },
      },
    ],
  },
];

export default routes;
