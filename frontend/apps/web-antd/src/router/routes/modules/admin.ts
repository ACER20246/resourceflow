import type { RouteRecordRaw } from 'vue-router';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      authority: ['super', 'admin', 'ADMIN'],
      icon: 'lucide:shield-check',
      order: 4,
      title: '运营管理',
    },
    name: 'AdminModule',
    path: '/admin',
    redirect: '/admin/room',
    children: [
      {
        name: 'AdminRoomManage',
        path: 'room',
        component: () => import('#/views/admin/room/index.vue'),
        meta: {
          icon: 'lucide:building-2',
          title: '研修室管理',
        },
      },
      {
        name: 'AdminCategoryManage',
        path: 'category',
        component: () => import('#/views/admin/category/index.vue'),
        meta: {
          icon: 'lucide:tag',
          title: '研修室分类管理',
        },
      },
      {
        name: 'AdminReservationManage',
        path: 'reservation',
        component: () => import('#/views/admin/reservation/index.vue'),
        meta: {
          icon: 'lucide:clipboard-check',
          title: '预约管理',
        },
      },
      {
        name: 'AdminWaitlistManage',
        path: 'waitlist',
        component: () => import('#/views/admin/waitlist/index.vue'),
        meta: {
          icon: 'lucide:list-ordered',
          title: '候补管理',
        },
      },
      {
        name: 'AdminSlotManage',
        path: 'slot',
        component: () => import('#/views/admin/slot/index.vue'),
        meta: {
          icon: 'lucide:clock',
          title: '时段管理',
        },
      },
      {
        name: 'AdminUsersManage',
        path: 'users',
        component: () => import('#/views/admin/users/index.vue'),
        meta: {
          icon: 'lucide:users',
          title: '用户管理',
        },
      },
      {
        name: 'AdminOperationLogManage',
        path: 'operation-log',
        component: () => import('#/views/admin/operation-log/index.vue'),
        meta: {
          icon: 'lucide:scroll-text',
          title: '操作审计日志',
        },
      },
    ],
  },
];

export default routes;
