import type { RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      hideChildrenInMenu: true,
      icon: 'lucide:bell',
      order: 6,
      title: '消息通知',
    },
    name: 'NotificationModule',
    path: '/notifications',
    redirect: '/notifications/index',
    children: [
      {
        name: 'NotificationCenter',
        path: 'index',
        component: () => import('#/views/notification/index.vue'),
        meta: {
          icon: 'lucide:bell',
          title: '消息通知',
        },
      },
    ],
  },
];

export default routes;
