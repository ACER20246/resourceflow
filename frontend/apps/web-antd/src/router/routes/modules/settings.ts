import type { RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      hideChildrenInMenu: true,
      icon: 'lucide:settings',
      order: 6,
      title: '设置',
    },
    name: 'SettingsModule',
    path: '/settings',
    redirect: '/settings/index',
    children: [
      {
        name: 'SettingsIndex',
        path: 'index',
        component: () => import('#/views/settings/index.vue'),
        meta: {
          icon: 'lucide:settings',
          title: '设置',
        },
      },
    ],
  },
];

export default routes;
