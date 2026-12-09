export interface UserInfo {
  id: number;
  password: string;
  realName: string;
  roles: string[];
  username: string;
  homePath?: string;
}

export interface TimezoneOption {
  offset: number;
  timezone: string;
}

export const MOCK_USERS: UserInfo[] = [
  {
    id: 0,
    password: '123456',
    realName: 'Vben',
    roles: ['super'],
    username: 'vben',
    homePath: '/dashboard/workspace',
  },
  {
    id: 1,
    password: '123456',
    realName: 'Admin',
    roles: ['admin'],
    username: 'admin',
    homePath: '/dashboard/workspace',
  },
  {
    id: 2,
    password: '123456',
    realName: 'Jack',
    roles: ['user'],
    username: 'jack',
    homePath: '/dashboard/workspace',
  },
];

export const MOCK_CODES = [
  // super
  {
    codes: ['AC_100100', 'AC_100110', 'AC_100120', 'AC_100010'],
    username: 'vben',
  },
  {
    // admin
    codes: ['AC_100010', 'AC_100020', 'AC_100030'],
    username: 'admin',
  },
  {
    // user
    codes: ['AC_1000001', 'AC_1000002'],
    username: 'jack',
  },
];

const dashboardMenus = [
  {
    meta: {
      order: -1,
      title: 'page.dashboard.title',
    },
    name: 'Dashboard',
    path: '/dashboard',
    redirect: '/dashboard/workspace',
    children: [
      {
        name: 'Workspace',
        path: 'workspace',
        component: '/dashboard/workspace/index',
        meta: {
          affixTab: true,
          title: 'page.dashboard.workspace',
        },
      },
    ],
  },
];

const studyRoomCommonMenus = [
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
        component: '/views/room/browse/index',
        meta: {
          icon: 'lucide:door-open',
          title: '研修空间',
        },
      },
    ],
  },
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
        component: '/views/reservation/list/index',
        meta: {
          icon: 'lucide:clipboard-list',
          title: '预约',
        },
      },
      {
        name: 'ReservationWaitlist',
        path: 'waitlist',
        component: '/views/reservation/waitlist/index',
        meta: {
          icon: 'lucide:list-ordered',
          title: '候补',
        },
      },
    ],
  },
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
        component: '/views/profile/index',
        meta: {
          icon: 'lucide:user',
          title: '个人中心',
        },
      },
    ],
  },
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
        component: '/views/settings/index',
        meta: {
          icon: 'lucide:settings',
          title: '设置',
        },
      },
    ],
  },
];

const studyRoomAdminMenus = [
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
        component: '/views/admin/room/index',
        meta: {
          icon: 'lucide:building-2',
          title: '研修室管理',
        },
      },
      {
        name: 'AdminCategoryManage',
        path: 'category',
        component: '/views/admin/category/index',
        meta: {
          icon: 'lucide:tag',
          title: '研修室分类管理',
        },
      },
      {
        name: 'AdminReservationManage',
        path: 'reservation',
        component: '/views/admin/reservation/index',
        meta: {
          icon: 'lucide:clipboard-check',
          title: '预约管理',
        },
      },
      {
        name: 'AdminWaitlistManage',
        path: 'waitlist',
        component: '/views/admin/waitlist/index',
        meta: {
          icon: 'lucide:list-ordered',
          title: '候补管理',
        },
      },
      {
        name: 'AdminUsersManage',
        path: 'users',
        component: '/views/admin/users/index',
        meta: {
          icon: 'lucide:users',
          title: '用户管理',
        },
      },
    ],
  },
];

export const MOCK_MENUS = [
  {
    menus: [...dashboardMenus, ...studyRoomCommonMenus, ...studyRoomAdminMenus],
    username: 'vben',
  },
  {
    menus: [...dashboardMenus, ...studyRoomCommonMenus, ...studyRoomAdminMenus],
    username: 'admin',
  },
  {
    menus: [...dashboardMenus, ...studyRoomCommonMenus],
    username: 'jack',
  },
];

export const MOCK_MENU_LIST = [
  {
    id: 1,
    name: 'Dashboard',
    status: 1,
    type: 'catalog',
    icon: 'lucide:layout-dashboard',
    path: '/dashboard',
    meta: {
      icon: 'lucide:layout-dashboard',
      order: -1,
      title: 'page.dashboard.title',
    },
    children: [
      {
        id: 102,
        pid: 1,
        status: 1,
        type: 'menu',
        name: 'Workspace',
        path: 'workspace',
        component: '/views/dashboard/workspace/index',
        meta: {
          affixTab: true,
          icon: 'carbon:workspace',
          title: 'page.dashboard.workspace',
        },
      },
    ],
  },
  {
    id: 2,
    meta: {
      icon: 'carbon:settings',
      order: 9997,
      title: 'system.title',
      badge: 'new',
      badgeType: 'normal',
      badgeVariants: 'primary',
    },
    status: 1,
    type: 'catalog',
    name: 'System',
    path: '/system',
    children: [
      {
        id: 201,
        pid: 2,
        path: '/system/menu',
        name: 'SystemMenu',
        authCode: 'System:Menu:List',
        status: 1,
        type: 'menu',
        meta: {
          icon: 'carbon:menu',
          title: 'system.menu.title',
        },
        component: '/system/menu/list',
        children: [
          {
            id: 20_101,
            pid: 201,
            name: 'SystemMenuCreate',
            status: 1,
            type: 'button',
            authCode: 'System:Menu:Create',
            meta: { title: 'common.create' },
          },
          {
            id: 20_102,
            pid: 201,
            name: 'SystemMenuEdit',
            status: 1,
            type: 'button',
            authCode: 'System:Menu:Edit',
            meta: { title: 'common.edit' },
          },
          {
            id: 20_103,
            pid: 201,
            name: 'SystemMenuDelete',
            status: 1,
            type: 'button',
            authCode: 'System:Menu:Delete',
            meta: { title: 'common.delete' },
          },
        ],
      },
      {
        id: 202,
        pid: 2,
        path: '/system/dept',
        name: 'SystemDept',
        status: 1,
        type: 'menu',
        authCode: 'System:Dept:List',
        meta: {
          icon: 'carbon:container-services',
          title: 'system.dept.title',
        },
        component: '/system/dept/list',
        children: [
          {
            id: 20_401,
            pid: 202,
            name: 'SystemDeptCreate',
            status: 1,
            type: 'button',
            authCode: 'System:Dept:Create',
            meta: { title: 'common.create' },
          },
          {
            id: 20_402,
            pid: 202,
            name: 'SystemDeptEdit',
            status: 1,
            type: 'button',
            authCode: 'System:Dept:Edit',
            meta: { title: 'common.edit' },
          },
          {
            id: 20_403,
            pid: 202,
            name: 'SystemDeptDelete',
            status: 1,
            type: 'button',
            authCode: 'System:Dept:Delete',
            meta: { title: 'common.delete' },
          },
        ],
      },
      {
        id: 203,
        pid: 2,
        path: '/system/dict',
        name: 'SystemDict',
        status: 1,
        type: 'menu',
        authCode: 'System:Dict:List',
        meta: {
          icon: 'mdi:book-cog-outline',
          title: 'system.dict.title',
        },
        component: '/system/dict/list',
        children: [
          {
            id: 20_501,
            pid: 203,
            name: 'SystemDictCreate',
            status: 1,
            type: 'button',
            authCode: 'System:Dict:Create',
            meta: { title: 'common.create' },
          },
          {
            id: 20_502,
            pid: 203,
            name: 'SystemDictEdit',
            status: 1,
            type: 'button',
            authCode: 'System:Dict:Edit',
            meta: { title: 'common.edit' },
          },
          {
            id: 20_503,
            pid: 203,
            name: 'SystemDictDelete',
            status: 1,
            type: 'button',
            authCode: 'System:Dict:Delete',
            meta: { title: 'common.delete' },
          },
        ],
      },
    ],
  },
  {
    id: 9,
    meta: {
      badgeType: 'dot',
      order: 9998,
      title: 'demos.vben.title',
      icon: 'carbon:data-center',
    },
    name: 'Project',
    path: '/vben-admin',
    type: 'catalog',
    status: 1,
    children: [
      {
        id: 901,
        pid: 9,
        name: 'VbenDocument',
        path: '/vben-admin/document',
        component: 'IFrameView',
        type: 'embedded',
        status: 1,
        meta: {
          icon: 'carbon:book',
          iframeSrc: 'https://doc.vben.pro',
          title: 'demos.vben.document',
        },
      },
      {
        id: 902,
        pid: 9,
        name: 'VbenGithub',
        path: '/vben-admin/github',
        component: 'IFrameView',
        type: 'link',
        status: 1,
        meta: {
          icon: 'carbon:logo-github',
          link: 'https://github.com/vbenjs/vue-vben-admin',
          title: 'Github',
        },
      },
      {
        id: 903,
        pid: 9,
        name: 'VbenAntdv',
        path: '/vben-admin/antdv',
        component: 'IFrameView',
        type: 'link',
        status: 0,
        meta: {
          icon: 'carbon:hexagon-vertical-solid',
          badgeType: 'dot',
          link: 'https://ant.vben.pro',
          title: 'demos.vben.antdv',
        },
      },
    ],
  },
  {
    id: 10,
    component: '_core/about/index',
    type: 'menu',
    status: 1,
    meta: {
      icon: 'lucide:copyright',
      order: 9999,
      title: 'demos.vben.about',
    },
    name: 'About',
    path: '/about',
  },
];

export function getMenuIds(menus: any[]) {
  const ids: number[] = [];
  menus.forEach((item) => {
    ids.push(item.id);
    if (item.children && item.children.length > 0) {
      ids.push(...getMenuIds(item.children));
    }
  });
  return ids;
}

/**
 * 时区选项
 */
export const TIME_ZONE_OPTIONS: TimezoneOption[] = [
  {
    offset: -5,
    timezone: 'America/New_York',
  },
  {
    offset: 0,
    timezone: 'Europe/London',
  },
  {
    offset: 8,
    timezone: 'Asia/Shanghai',
  },
  {
    offset: 9,
    timezone: 'Asia/Tokyo',
  },
  {
    offset: 9,
    timezone: 'Asia/Seoul',
  },
];
