export interface MockCategory {
  categoryId: number;
  name: string;
  description: string;
  status: 'ENABLED' | 'DISABLED';
  createdAt: string;
  updatedAt: string;
}

export interface MockRoom {
  resourceId: number;
  categoryId: number;
  name: string;
  location: string;
  capacity: number;
  description: string;
  coverImage?: string;
  status: 'ENABLED' | 'DISABLED';
  createdAt: string;
  updatedAt: string;
}

export interface MockSlot {
  slotId: number;
  resourceId: number;
  startTime: string;
  endTime: string;
  slotDate: string;
  bookingCapacity: number;
  reservedCount: number;
  version: number;
  status: 'AVAILABLE' | 'FULL' | 'DISABLED' | 'EXPIRED';
}

export interface MockReservation {
  reservationId: number;
  userId: number;
  userName: string;
  studentNumber: string;
  resourceId: number;
  resourceName: string;
  slotId: number;
  slotDate: string;
  startTime: string;
  endTime: string;
  status: 'CONFIRMED' | 'CANCELLED' | 'COMPLETED' | 'EXPIRED';
  remark?: string;
  createdAt: string;
  cancelledAt: string | null;
  completedAt: string | null;
  checkedInAt: string | null;
  checkinDeadline: string;
  canCheckIn: boolean;
}

export interface MockWaitlist {
  waitlistId: number;
  userId: number;
  slotId: number;
  resourceId: number;
  resourceName: string;
  slotDate: string;
  startTime: string;
  endTime: string;
  status: 'WAITING' | 'PROMOTED' | 'CANCELLED' | 'EXPIRED';
  queueNo: number;
  createdAt: string;
}

export interface MockUser {
  userId: number;
  username: string;
  realName: string;
  studentNumber: string;
  roles: string[];
  status: 'ENABLED' | 'DISABLED';
  email: string;
  createdAt: string;
}

// 空间分类种子数据
export const mockCategories: MockCategory[] = [
  {
    categoryId: 1,
    name: '小型讨论室',
    description: '4-6 人，适合小组研讨、课程答辩',
    status: 'ENABLED',
    createdAt: '2026-09-01T09:10:00',
    updatedAt: '2026-09-01T09:10:00',
  },
  {
    categoryId: 2,
    name: '中型研讨室',
    description: '8-12 人，配备高清会议投屏与白板',
    status: 'ENABLED',
    createdAt: '2026-09-01T09:10:00',
    updatedAt: '2026-09-01T09:10:00',
  },
  {
    categoryId: 3,
    name: '多媒体学术厅',
    description: '15-25 人，适合学术报告、科研沙龙',
    status: 'ENABLED',
    createdAt: '2026-09-01T09:10:00',
    updatedAt: '2026-09-01T09:10:00',
  },
  {
    categoryId: 4,
    name: '考研静音研修间',
    description: '单人独立静音仓，全天静音沉浸学习',
    status: 'ENABLED',
    createdAt: '2026-09-01T09:10:00',
    updatedAt: '2026-09-01T09:10:00',
  },
];

// 研修室种子数据
export const mockRooms: MockRoom[] = [
  {
    resourceId: 1,
    categoryId: 1,
    name: 'A101 启思研讨室',
    location: '图书馆 1 楼东区 A101',
    capacity: 6,
    description: '配备无尘磁吸白板、4K 投屏电视、电源插座及舒适人体工学椅。',
    coverImage: 'https://images.unsplash.com/photo-1497366216548-37526070297c?w=600&q=80',
    status: 'ENABLED',
    createdAt: '2026-09-05T09:30:00',
    updatedAt: '2026-09-05T09:30:00',
  },
  {
    resourceId: 2,
    categoryId: 1,
    name: 'A102 极客研讨室',
    location: '图书馆 1 楼东区 A102',
    capacity: 6,
    description: '配有双屏扩展坞、千兆网口及降噪隔音玻璃，适合软件开发研讨。',
    coverImage: 'https://images.unsplash.com/photo-1517502884422-41eaead166d4?w=600&q=80',
    status: 'ENABLED',
    createdAt: '2026-09-05T09:30:00',
    updatedAt: '2026-09-05T09:30:00',
  },
  {
    resourceId: 3,
    categoryId: 2,
    name: 'B201 博雅会议厅',
    location: '图书馆 2 楼西区 B201',
    capacity: 12,
    description: '配置 85 寸智慧黑板、全向麦克风、会议音响系统，支持跨校区远程答辩。',
    coverImage: 'https://images.unsplash.com/photo-1511578314322-379afb476865?w=600&q=80',
    status: 'ENABLED',
    createdAt: '2026-09-06T10:00:00',
    updatedAt: '2026-09-06T10:00:00',
  },
  {
    resourceId: 4,
    categoryId: 2,
    name: 'B203 求真研讨室',
    location: '图书馆 2 楼西区 B203',
    capacity: 10,
    description: '环形会议桌、移动白板架、中央空调及静音地毯。',
    coverImage: 'https://images.unsplash.com/photo-1524758631624-e2822e304c36?w=600&q=80',
    status: 'ENABLED',
    createdAt: '2026-09-06T10:00:00',
    updatedAt: '2026-09-06T10:00:00',
  },
  {
    resourceId: 5,
    categoryId: 3,
    name: 'C301 学术报告厅',
    location: '图书馆 3 楼学术中心 C301',
    capacity: 25,
    description: '剧院式阶梯布局，激光投影仪、电动幕布、讲台独立拾音麦克风。',
    coverImage: 'https://images.unsplash.com/photo-1562564055-71e051d33c19?w=600&q=80',
    status: 'ENABLED',
    createdAt: '2026-09-08T14:00:00',
    updatedAt: '2026-09-08T14:00:00',
  },
  {
    resourceId: 6,
    categoryId: 4,
    name: 'D401 独立静思舱',
    location: '图书馆 4 楼北区 D401',
    capacity: 1,
    description: '超静音隔音仓，可调色温护眼阅读灯、双孔插座、通风换气系统。',
    coverImage: 'https://images.unsplash.com/photo-1555041469-a586c61ea9bc?w=600&q=80',
    status: 'DISABLED',
    createdAt: '2026-09-08T15:00:00',
    updatedAt: '2026-09-08T15:00:00',
  },
];

const d = (offsetDays: number) =>
  new Date(Date.now() + offsetDays * 86400 * 1000).toISOString().slice(0, 10);
const dt = (offsetDays: number, timeStr: string) =>
  `${d(offsetDays)}T${timeStr}`;

// 预约记录种子数据（丰富版）
export const mockReservations: MockReservation[] = [
  {
    reservationId: 101,
    userId: 2,
    userName: '张三',
    studentNumber: '2023010101',
    resourceId: 1,
    resourceName: 'A101 启思研讨室',
    slotId: 1,
    slotDate: d(0),
    startTime: '08:30:00',
    endTime: '10:00:00',
    status: 'CONFIRMED',
    remark: '毕业设计开题小组讨论',
    createdAt: dt(-1, '10:00:00'),
    cancelledAt: null,
    completedAt: null,
    checkedInAt: null,
    checkinDeadline: `${d(0)}T08:45:00`,
    canCheckIn: true,
  },
  {
    reservationId: 102,
    userId: 2,
    userName: '张三',
    studentNumber: '2023010101',
    resourceId: 3,
    resourceName: 'B201 博雅会议厅',
    slotId: 3,
    slotDate: d(-1),
    startTime: '14:00:00',
    endTime: '15:30:00',
    status: 'COMPLETED',
    remark: '计算机视觉学术周会',
    createdAt: dt(-3, '09:00:00'),
    cancelledAt: null,
    completedAt: dt(-1, '15:30:00'),
    checkedInAt: dt(-1, '14:05:00'),
    checkinDeadline: `${d(-1)}T14:15:00`,
    canCheckIn: false,
  },
  {
    reservationId: 103,
    userId: 2,
    userName: '张三',
    studentNumber: '2023010101',
    resourceId: 2,
    resourceName: 'A102 极客研讨室',
    slotId: 4,
    slotDate: d(-3),
    startTime: '15:45:00',
    endTime: '17:15:00',
    status: 'CANCELLED',
    remark: '因课程临时调课取消',
    createdAt: dt(-5, '11:00:00'),
    cancelledAt: dt(-3, '10:00:00'),
    completedAt: null,
    checkedInAt: null,
    checkinDeadline: '',
    canCheckIn: false,
  },
  {
    reservationId: 104,
    userId: 2,
    userName: '张三',
    studentNumber: '2023010101',
    resourceId: 4,
    resourceName: 'B203 求真研讨室',
    slotId: 7,
    slotDate: d(1),
    startTime: '10:15:00',
    endTime: '11:45:00',
    status: 'CONFIRMED',
    remark: '数字图像处理期末冲刺',
    createdAt: dt(-1, '15:30:00'),
    cancelledAt: null,
    completedAt: null,
    checkedInAt: null,
    checkinDeadline: `${d(1)}T10:30:00`,
    canCheckIn: false,
  },
  {
    reservationId: 105,
    userId: 2,
    userName: '张三',
    studentNumber: '2023010101',
    resourceId: 5,
    resourceName: 'C301 学术报告厅',
    slotId: 10,
    slotDate: d(-7),
    startTime: '14:00:00',
    endTime: '15:30:00',
    status: 'COMPLETED',
    remark: '嵌入式系统组会',
    createdAt: dt(-9, '09:30:00'),
    cancelledAt: null,
    completedAt: dt(-7, '15:30:00'),
    checkedInAt: dt(-7, '14:08:00'),
    checkinDeadline: `${d(-7)}T14:15:00`,
    canCheckIn: false,
  },
  {
    reservationId: 106,
    userId: 2,
    userName: '张三',
    studentNumber: '2023010101',
    resourceId: 2,
    resourceName: 'A102 极客研讨室',
    slotId: 15,
    slotDate: d(-14),
    startTime: '18:30:00',
    endTime: '20:30:00',
    status: 'EXPIRED',
    remark: 'WebGL 专题研讨',
    createdAt: dt(-15, '17:00:00'),
    cancelledAt: null,
    completedAt: null,
    checkedInAt: null,
    checkinDeadline: `${d(-14)}T18:45:00`,
    canCheckIn: false,
  },
  // 其他用户的预约（管理员视角）
  {
    reservationId: 107,
    userId: 3,
    userName: '李四',
    studentNumber: '2023010202',
    resourceId: 1,
    resourceName: 'A101 启思研讨室',
    slotId: 20,
    slotDate: d(0),
    startTime: '10:15:00',
    endTime: '11:45:00',
    status: 'CONFIRMED',
    remark: '高等代数复习',
    createdAt: dt(-2, '14:00:00'),
    cancelledAt: null,
    completedAt: null,
    checkedInAt: null,
    checkinDeadline: `${d(0)}T10:30:00`,
    canCheckIn: true,
  },
  {
    reservationId: 108,
    userId: 4,
    userName: '王五',
    studentNumber: '2022009901',
    resourceId: 3,
    resourceName: 'B201 博雅会议厅',
    slotId: 25,
    slotDate: d(2),
    startTime: '14:00:00',
    endTime: '15:30:00',
    status: 'CONFIRMED',
    remark: '操作系统组会',
    createdAt: dt(-1, '09:00:00'),
    cancelledAt: null,
    completedAt: null,
    checkedInAt: null,
    checkinDeadline: `${d(2)}T14:15:00`,
    canCheckIn: false,
  },
];

// 候补记录种子数据（丰富版）
export const mockWaitlists: MockWaitlist[] = [
  {
    waitlistId: 201,
    userId: 2,
    slotId: 2,
    resourceId: 1,
    resourceName: 'A101 启思研讨室',
    slotDate: d(0),
    startTime: '10:15:00',
    endTime: '11:45:00',
    status: 'WAITING',
    queueNo: 1,
    createdAt: dt(-1, '11:00:00'),
  },
  {
    waitlistId: 202,
    userId: 2,
    slotId: 5,
    resourceId: 3,
    resourceName: 'B201 博雅会议厅',
    slotDate: d(1),
    startTime: '08:30:00',
    endTime: '10:00:00',
    status: 'WAITING',
    queueNo: 2,
    createdAt: dt(-1, '15:00:00'),
  },
  {
    waitlistId: 203,
    userId: 2,
    slotId: 8,
    resourceId: 4,
    resourceName: 'B203 求真研讨室',
    slotDate: d(-2),
    startTime: '14:00:00',
    endTime: '15:30:00',
    status: 'PROMOTED',
    queueNo: 1,
    createdAt: dt(-4, '09:00:00'),
  },
  {
    waitlistId: 204,
    userId: 2,
    slotId: 12,
    resourceId: 5,
    resourceName: 'C301 学术报告厅',
    slotDate: d(-5),
    startTime: '15:45:00',
    endTime: '17:15:00',
    status: 'CANCELLED',
    queueNo: 3,
    createdAt: dt(-6, '10:00:00'),
  },
  // 其他用户的候补（管理员视角）
  {
    waitlistId: 205,
    userId: 3,
    slotId: 20,
    resourceId: 2,
    resourceName: 'A102 极客研讨室',
    slotDate: d(0),
    startTime: '10:15:00',
    endTime: '11:45:00',
    status: 'WAITING',
    queueNo: 1,
    createdAt: dt(-1, '13:00:00'),
  },
];

// 用户种子数据
export const mockUsers: MockUser[] = [
  {
    userId: 1,
    username: 'vben',
    realName: '超级管理员',
    studentNumber: 'ADMIN001',
    roles: ['super'],
    status: 'ENABLED',
    email: 'vben@example.com',
    createdAt: '2026-09-01T08:00:00',
  },
  {
    userId: 2,
    username: 'jack',
    realName: '张三',
    studentNumber: '2023010101',
    roles: ['user'],
    status: 'ENABLED',
    email: 'zhangsan@student.edu.cn',
    createdAt: '2026-09-10T09:00:00',
  },
  {
    userId: 3,
    username: 'admin',
    realName: '管理员',
    studentNumber: 'ADMIN002',
    roles: ['admin'],
    status: 'ENABLED',
    email: 'admin@example.com',
    createdAt: '2026-09-01T08:30:00',
  },
  {
    userId: 4,
    username: 'lisi',
    realName: '李四',
    studentNumber: '2023010202',
    roles: ['user'],
    status: 'ENABLED',
    email: 'lisi@student.edu.cn',
    createdAt: '2026-09-11T10:00:00',
  },
  {
    userId: 5,
    username: 'wangwu',
    realName: '王五',
    studentNumber: '2022009901',
    roles: ['user'],
    status: 'DISABLED',
    email: 'wangwu@student.edu.cn',
    createdAt: '2026-09-12T11:00:00',
  },
  {
    userId: 6,
    username: 'zhaoliu',
    realName: '赵六',
    studentNumber: '2024001001',
    roles: ['user'],
    status: 'ENABLED',
    email: 'zhaoliu@student.edu.cn',
    createdAt: '2026-09-15T09:30:00',
  },
];

// 生成时段辅助函数
export function generateSlotsForDate(resourceId: number, dateStr: string): MockSlot[] {
  const timeTemplates = [
    { start: '08:30:00', end: '10:00:00' },
    { start: '10:15:00', end: '11:45:00' },
    { start: '14:00:00', end: '15:30:00' },
    { start: '15:45:00', end: '17:15:00' },
    { start: '18:30:00', end: '20:30:00' },
  ];

  return timeTemplates.map((item, index) => {
    const slotId = resourceId * 100 + (index + 1);
    // 判断是否在已有预约中
    const isBooked = mockReservations.some(
      (r) =>
        r.resourceId === resourceId &&
        r.slotDate === dateStr &&
        r.startTime === item.start &&
        r.status === 'CONFIRMED',
    );

    return {
      slotId,
      resourceId,
      slotDate: dateStr,
      startTime: item.start,
      endTime: item.end,
      bookingCapacity: 1,
      reservedCount: isBooked ? 1 : 0,
      version: 0,
      status: isBooked ? 'FULL' : 'AVAILABLE',
    };
  });
}
