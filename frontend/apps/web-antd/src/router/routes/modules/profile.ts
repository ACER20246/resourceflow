import type { RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      hideChildrenInMenu: true,
      icon: 'lucide:user',
      order: 5,
      title: '个人中心',
    },
    name: 'ProfileModule',
    path: '/profile',
    redirect: '/profile/index',
    children: [
      {
        name: 'ProfileIndex',
        path: 'index',
        component: () => import('#/views/profile/index.vue'),
        meta: {
          icon: 'lucide:user',
          title: '个人中心',
        },
      },
    ],
  },
];

export default routes;
