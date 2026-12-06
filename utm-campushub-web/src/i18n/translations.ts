export type Lang = 'en' | 'ms' | 'zh';

export interface TranslationSchema {
    common: {
        appName: string;
        loading: string;
        logout: string;
        studentRole: string;
        adminRole: string;
        creditLabel: string;
        creditsUnit: string;
        refresh: string;
        all: string;
        status: {
            CONFIRMED: string;
            CHECKED_IN: string;
            CANCELLED: string;
            NO_SHOW: string;
            WAITING: string;
            PROMOTED: string;
            EXPIRED: string;
        };
        resourceType: {
            VENUE: string;
            EQUIPMENT: string;
            EVENT: string;
            CARPOOL: string;
        };
    };
    auth: {
        subtitle: string;
        tabSignIn: string;
        tabRegister: string;
        demoStudent: string;
        demoAdmin: string;
        matricOrStaffLabel: string;
        matricLabel: string;
        matricPlaceholderLogin: string;
        matricPlaceholderReg: string;
        fullNameLabel: string;
        fullNamePlaceholder: string;
        emailLabel: string;
        emailPlaceholder: string;
        passwordLabel: string;
        passwordPlaceholderLogin: string;
        passwordPlaceholderReg: string;
        confirmPasswordLabel: string;
        confirmPasswordPlaceholder: string;
        submitSignIn: string;
        submittingSignIn: string;
        submitRegister: string;
        submittingRegister: string;
        badgeIdempotent: string;
        badgeSecurity: string;
        errInvalidMatric: string;
        errInvalidEmail: string;
        errWeakPassword: string;
        errPasswordMismatch: string;
        errLoginFailed: string;
        errRegisterFailed: string;
    };
    student: {
        tabBrowse: string;
        tabBookings: string;
        tabCredits: string;
        minCreditReq: string;
        maxPerUser: string;
        quotaLeft: string;
        fullQuota: string;
        bookNow: string;
        booking: string;
        joinWaitlist: string;
        joining: string;
        creditTooLow: string;
        noResources: string;
        myBookingsTitle: string;
        noBookings: string;
        qrTokenLabel: string;
        cancelBooking: string;
        myWaitlistTitle: string;
        noWaitlist: string;
        waitlistHint: string;
        creditLedgerTitle: string;
        creditLedgerDesc: string;
        colReason: string;
        colChange: string;
        colBalance: string;
        colTime: string;
        noCreditLogs: string;
        toastBooked: string;
        toastWaitlisted: string;
        toastCancelled: string;
    };
    admin: {
        title: string;
        subtitle: string;
        createTitle: string;
        fieldType: string;
        fieldTitle: string;
        fieldLocation: string;
        fieldDate: string;
        fieldStart: string;
        fieldEnd: string;
        fieldQuota: string;
        fieldMinCredit: string;
        fieldAttrs: string;
        btnCreate: string;
        creating: string;
        inventoryTitle: string;
        inventoryHint: string;
        btnRestock: string;
        qrTitle: string;
        qrPlaceholder: string;
        btnVerifyQr: string;
        bookingsTitle: string;
        colBookingNo: string;
        colStudent: string;
        colResource: string;
        colSlot: string;
        colStatus: string;
        colActions: string;
        btnCheckIn: string;
        btnNoShow: string;
        noBookings: string;
        toastCreated: string;
        toastRestocked: string;
        toastCheckedIn: string;
        toastNoShow: string;
    };
}

export const translations: Record<Lang, TranslationSchema> = {
    en: {
        common: {
            appName: 'UTM CampusHub',
            loading: 'Loading UTM CampusHub...',
            logout: 'Logout',
            studentRole: 'Student',
            adminRole: 'Club Admin',
            creditLabel: 'Credit Score',
            creditsUnit: 'pts',
            refresh: 'Refresh',
            all: 'All',
            status: {
                CONFIRMED: 'Confirmed',
                CHECKED_IN: 'Checked In',
                CANCELLED: 'Cancelled',
                NO_SHOW: 'No-Show',
                WAITING: 'Waiting (FIFO)',
                PROMOTED: 'Auto-Promoted',
                EXPIRED: 'Expired',
            },
            resourceType: {
                VENUE: 'Venues',
                EQUIPMENT: 'Equipment',
                EVENT: 'Events',
                CARPOOL: 'Carpool',
            },
        },
        auth: {
            subtitle: 'Modular Monolith · Redis Lua Atomic Booking · Dual-JWT Auth',
            tabSignIn: 'Sign In',
            tabRegister: 'Student Register',
            demoStudent: 'Demo Student (A21EC0001)',
            demoAdmin: 'Club Admin (ADM001)',
            matricOrStaffLabel: 'Matric / Staff ID',
            matricLabel: 'UTM Matric Number',
            matricPlaceholderLogin: 'Enter Matric or Staff ID',
            matricPlaceholderReg: 'e.g. A22EC0108',
            fullNameLabel: 'Full Name (as per Matric Card)',
            fullNamePlaceholder: 'e.g. Nurul Aina Binti Ahmad',
            emailLabel: 'UTM Official Email',
            emailPlaceholder: 'name@graduate.utm.my',
            passwordLabel: 'Password',
            passwordPlaceholderLogin: 'Enter password',
            passwordPlaceholderReg: 'Min 8 chars, letters + numbers',
            confirmPasswordLabel: 'Confirm Password',
            confirmPasswordPlaceholder: 'Re-enter password',
            submitSignIn: 'Sign In to CampusHub',
            submittingSignIn: 'Authenticating...',
            submitRegister: 'Register & Start Booking (100 Credits)',
            submittingRegister: 'Creating Student Account...',
            badgeIdempotent: 'Idempotent API Ready',
            badgeSecurity: 'RBAC + JWT Rotation',
            errInvalidMatric: 'Invalid UTM Matric No. format (e.g. A22EC0108)',
            errInvalidEmail: 'Please use your official UTM email (@graduate.utm.my or @utm.my)',
            errWeakPassword: 'Password must be at least 8 characters with both letters and numbers',
            errPasswordMismatch: 'Passwords do not match',
            errLoginFailed: 'Login failed',
            errRegisterFailed: 'Registration failed',
        },
        student: {
            tabBrowse: 'Browse Campus Resources',
            tabBookings: 'My Bookings & Waitlist',
            tabCredits: 'Credit Score Ledger',
            minCreditReq: 'Min Credit',
            maxPerUser: 'Max/User',
            quotaLeft: 'slots left',
            fullQuota: 'Full (0 left)',
            bookNow: 'Book Now',
            booking: 'Booking...',
            joinWaitlist: 'Join Waitlist',
            joining: 'Joining...',
            creditTooLow: 'Low Credit',
            noResources: 'No campus resources available under this category.',
            myBookingsTitle: 'Active & Past Bookings',
            noBookings: 'You have not made any bookings yet.',
            qrTokenLabel: 'Check-In QR Token',
            cancelBooking: 'Cancel Booking',
            myWaitlistTitle: 'FIFO Waitlist Queue',
            noWaitlist: 'You are not in any waitlist.',
            waitlistHint: 'You will be automatically promoted to Confirmed once a slot is released.',
            creditLedgerTitle: 'Personal Credit Score Ledger',
            creditLedgerDesc: 'On-time check-in earns +2 pts; unexcused no-show deducts -15 pts.',
            colReason: 'Activity / Reason',
            colChange: 'Delta',
            colBalance: 'Balance',
            colTime: 'Timestamp',
            noCreditLogs: 'No credit transactions recorded yet.',
            toastBooked: 'Booking confirmed! QR check-in pass generated.',
            toastWaitlisted: 'Added to FIFO waitlist! Auto-promotion is active.',
            toastCancelled: 'Booking cancelled and quota released.',
        },
        admin: {
            title: 'Club & Facility Admin Console',
            subtitle: 'Manage UTM resources, release quota to trigger FIFO waitlist promotion, and verify check-ins',
            createTitle: 'Publish New Resource & Slot',
            fieldType: 'Category',
            fieldTitle: 'Resource Title',
            fieldLocation: 'Campus Location',
            fieldDate: 'Slot Date',
            fieldStart: 'Start Time',
            fieldEnd: 'End Time',
            fieldQuota: 'Total Quota',
            fieldMinCredit: 'Min Credit',
            fieldAttrs: 'Extra Attributes (JSON)',
            btnCreate: 'Publish Resource',
            creating: 'Publishing...',
            inventoryTitle: 'Live Slot Inventories (Redis + DB)',
            inventoryHint: 'Click +1 Release to test automatic FIFO waitlist promotion',
            btnRestock: '+1 Release',
            qrTitle: 'Quick QR Check-In Verification',
            qrPlaceholder: 'Paste student QR token (e.g. QR-...)',
            btnVerifyQr: 'Verify Check-In',
            bookingsTitle: 'All Campus Bookings',
            colBookingNo: 'Booking No.',
            colStudent: 'Student',
            colResource: 'Resource',
            colSlot: 'Date & Time',
            colStatus: 'Status',
            colActions: 'Actions',
            btnCheckIn: 'Check-In (+2)',
            btnNoShow: 'No-Show (-15)',
            noBookings: 'No booking records found.',
            toastCreated: 'New resource and slot published!',
            toastRestocked: 'Quota +1 released! First waiting student promoted if queued.',
            toastCheckedIn: 'Student checked in (+2 credit points).',
            toastNoShow: 'Marked as No-Show (-15 credit points deducted).',
        },
    },

    ms: {
        common: {
            appName: 'UTM CampusHub',
            loading: 'Memuatkan UTM CampusHub...',
            logout: 'Log Keluar',
            studentRole: 'Pelajar',
            adminRole: 'Pentadbir Kelab',
            creditLabel: 'Mata Kredit',
            creditsUnit: 'mata',
            refresh: 'Muat Semula',
            all: 'Semua',
            status: {
                CONFIRMED: 'Disahkan',
                CHECKED_IN: 'Daftar Masuk',
                CANCELLED: 'Dibatalkan',
                NO_SHOW: 'Tidak Hadir',
                WAITING: 'Menunggu (FIFO)',
                PROMOTED: 'Dinaikkan Automatik',
                EXPIRED: 'Tamat Tempoh',
            },
            resourceType: {
                VENUE: 'Gelanggang & Bilik',
                EQUIPMENT: 'Peralatan',
                EVENT: 'Acara Kampus',
                CARPOOL: 'Kongsi Kereta',
            },
        },
        auth: {
            subtitle: 'Monolit Modular · Tempahan Atomik Redis Lua · Dwi-JWT',
            tabSignIn: 'Log Masuk',
            tabRegister: 'Daftar Pelajar',
            demoStudent: 'Pelajar Demo (A21EC0001)',
            demoAdmin: 'Pentadbir Kelab (ADM001)',
            matricOrStaffLabel: 'No. Matrik / ID Staf',
            matricLabel: 'No. Matrik UTM',
            matricPlaceholderLogin: 'Masukkan No. Matrik atau ID Staf',
            matricPlaceholderReg: 'cth. A22EC0108',
            fullNameLabel: 'Nama Penuh (Seperti Kad Matrik)',
            fullNamePlaceholder: 'cth. Nurul Aina Binti Ahmad',
            emailLabel: 'E-mel Rasmi UTM',
            emailPlaceholder: 'nama@graduate.utm.my',
            passwordLabel: 'Kata Laluan',
            passwordPlaceholderLogin: 'Masukkan kata laluan',
            passwordPlaceholderReg: 'Min 8 aksara, huruf + nombor',
            confirmPasswordLabel: 'Sahkan Kata Laluan',
            confirmPasswordPlaceholder: 'Masukkan semula kata laluan',
            submitSignIn: 'Log Masuk ke CampusHub',
            submittingSignIn: 'Mengesahkan...',
            submitRegister: 'Daftar & Mula Menempah (100 Kredit)',
            submittingRegister: 'Mendaftar Akaun Pelajar...',
            badgeIdempotent: 'API Idempoten Sedia',
            badgeSecurity: 'RBAC + Putaran JWT',
            errInvalidMatric: 'Format No. Matrik UTM tidak sah (cth. A22EC0108)',
            errInvalidEmail: 'Sila guna e-mel rasmi UTM (@graduate.utm.my atau @utm.my)',
            errWeakPassword: 'Kata laluan mesti sekurang-kurangnya 8 aksara dengan huruf dan nombor',
            errPasswordMismatch: 'Kata laluan tidak sepadan',
            errLoginFailed: 'Log masuk gagal',
            errRegisterFailed: 'Pendaftaran gagal',
        },
        student: {
            tabBrowse: 'Terokai Sumber Kampus',
            tabBookings: 'Tempahan & Senarai Menunggu',
            tabCredits: 'Rekod Mata Kredit',
            minCreditReq: 'Kredit Min',
            maxPerUser: 'Had/Pelajar',
            quotaLeft: 'slot berbaki',
            fullQuota: 'Penuh (0 baki)',
            bookNow: 'Tempah Sekarang',
            booking: 'Menempah...',
            joinWaitlist: 'Sertai Senarai Menunggu',
            joining: 'Menyertai...',
            creditTooLow: 'Kredit Rendah',
            noResources: 'Tiada sumber kampus ditemui dalam kategori ini.',
            myBookingsTitle: 'Tempahan Aktif & Terdahulu',
            noBookings: 'Anda belum membuat sebarang tempahan.',
            qrTokenLabel: 'Token QR Daftar Masuk',
            cancelBooking: 'Batal Tempahan',
            myWaitlistTitle: 'Giliran Senarai Menunggu (FIFO)',
            noWaitlist: 'Anda tiada dalam mana-mana senarai menunggu.',
            waitlistHint: 'Tempahan anda akan disahkan secara automatik sebaik sahaja slot dilepaskan.',
            creditLedgerTitle: 'Lejar Mata Kredit Peribadi',
            creditLedgerDesc: 'Daftar masuk tepat masa +2 mata; tidak hadir tanpa sebab ditolak -15 mata.',
            colReason: 'Aktiviti / Sebab',
            colChange: 'Perubahan',
            colBalance: 'Baki',
            colTime: 'Masa',
            noCreditLogs: 'Tiada rekod transaksi kredit setakat ini.',
            toastBooked: 'Tempahan disahkan! Pas QR daftar masuk telah dijana.',
            toastWaitlisted: 'Berjaya menyertai senarai menunggu FIFO!',
            toastCancelled: 'Tempahan dibatalkan dan kuota telah dilepaskan.',
        },
        admin: {
            title: 'Konsol Pentadbir Kelab & Fasiliti',
            subtitle: 'Urus sumber UTM, lepaskan kuota untuk giliran FIFO, dan sahkan daftar masuk pelajar',
            createTitle: 'Terbitkan Sumber & Slot Baharu',
            fieldType: 'Kategori',
            fieldTitle: 'Nama Sumber',
            fieldLocation: 'Lokasi Kampus',
            fieldDate: 'Tarikh Slot',
            fieldStart: 'Masa Mula',
            fieldEnd: 'Masa Tamat',
            fieldQuota: 'Jumlah Kuota',
            fieldMinCredit: 'Kredit Min',
            fieldAttrs: 'Atribut Tambahan (JSON)',
            btnCreate: 'Terbitkan Sumber',
            creating: 'Menerbitkan...',
            inventoryTitle: 'Inventori Slot Langsung (Redis + DB)',
            inventoryHint: 'Klik +1 Lepas Kuota untuk menguji kenaikan automatik senarai menunggu',
            btnRestock: '+1 Lepas Kuota',
            qrTitle: 'Pengesahan Daftar Masuk QR Pantas',
            qrPlaceholder: 'Tampal token QR pelajar (cth. QR-...)',
            btnVerifyQr: 'Sahkan Daftar Masuk',
            bookingsTitle: 'Semua Tempahan Kampus',
            colBookingNo: 'No. Tempahan',
            colStudent: 'Pelajar',
            colResource: 'Sumber',
            colSlot: 'Tarikh & Masa',
            colStatus: 'Status',
            colActions: 'Tindakan',
            btnCheckIn: 'Daftar Masuk (+2)',
            btnNoShow: 'Tidak Hadir (-15)',
            noBookings: 'Tiada rekod tempahan ditemui.',
            toastCreated: 'Sumber dan slot baharu berjaya diterbitkan!',
            toastRestocked: 'Kuota +1 dilepaskan! Pelajar terawal dalam giliran telah disahkan.',
            toastCheckedIn: 'Pelajar berjaya daftar masuk (+2 mata kredit).',
            toastNoShow: 'Direkodkan sebagai Tidak Hadir (-15 mata kredit ditolak).',
        },
    },

    zh: {
        common: {
            appName: 'UTM CampusHub',
            loading: '正在加载 UTM 校园资源预约平台...',
            logout: '退出登录',
            studentRole: '学生端',
            adminRole: '社团管理员',
            creditLabel: '信用分',
            creditsUnit: '分',
            refresh: '刷新数据',
            all: '全部资源',
            status: {
                CONFIRMED: '已确认',
                CHECKED_IN: '已签到核销',
                CANCELLED: '已取消',
                NO_SHOW: '违约失约',
                WAITING: '候补排队中',
                PROMOTED: '已自动转正',
                EXPIRED: '已过期',
            },
            resourceType: {
                VENUE: '场馆与讨论室',
                EQUIPMENT: '实验与摄影器材',
                EVENT: '校园活动',
                CARPOOL: '校园拼车',
            },
        },
        auth: {
            subtitle: '模块化单体架构 · Redis Lua 原子防超卖 · 双令牌鉴权',
            tabSignIn: '账号登录',
            tabRegister: '学生学号注册',
            demoStudent: '演示学生 (A21EC0001)',
            demoAdmin: '社团管理员 (ADM001)',
            matricOrStaffLabel: '学号 / 教工号',
            matricLabel: 'UTM 学生学号',
            matricPlaceholderLogin: '请输入学号或管理员账号',
            matricPlaceholderReg: '例如 A22EC0108',
            fullNameLabel: '学生全名（与学生卡一致）',
            fullNamePlaceholder: '例如 Nurul Aina Binti Ahmad',
            emailLabel: 'UTM 官方校园邮箱',
            emailPlaceholder: 'name@graduate.utm.my',
            passwordLabel: '登录密码',
            passwordPlaceholderLogin: '请输入密码',
            passwordPlaceholderReg: '至少 8 位，需同时包含字母和数字',
            confirmPasswordLabel: '确认密码',
            confirmPasswordPlaceholder: '请再次输入密码',
            submitSignIn: '登录 CampusHub',
            submittingSignIn: '正在验证身份...',
            submitRegister: '立即注册并领取 100 初始信用分',
            submittingRegister: '正在创建学生账号...',
            badgeIdempotent: '幂等防重接口就绪',
            badgeSecurity: 'RBAC 权限 + 双令牌轮换',
            errInvalidMatric: 'UTM 学号格式不正确（例如 A22EC0108）',
            errInvalidEmail: '请使用 UTM 官方校园邮箱（@graduate.utm.my 或 @utm.my）',
            errWeakPassword: '密码长度至少 8 位，且必须同时包含字母和数字',
            errPasswordMismatch: '两次输入的密码不一致',
            errLoginFailed: '登录失败，请检查学号或密码',
            errRegisterFailed: '注册失败，请检查填写信息',
        },
        student: {
            tabBrowse: '浏览校园资源',
            tabBookings: '我的预约与候补',
            tabCredits: '个人信用账本',
            minCreditReq: '最低信用分',
            maxPerUser: '每人限额',
            quotaLeft: '个名额剩余',
            fullQuota: '已满员 (剩余 0)',
            bookNow: '立即预约',
            booking: '抢号提交中...',
            joinWaitlist: '加入 FIFO 候补',
            joining: '加入候补中...',
            creditTooLow: '信用分不足',
            noResources: '当前分类下暂无可预约的校园资源。',
            myBookingsTitle: '有效与历史预约订单',
            noBookings: '你还没有提交过任何预约记录。',
            qrTokenLabel: '到场核销 QR 凭证码',
            cancelBooking: '取消预约',
            myWaitlistTitle: 'FIFO 先入先出候补队列',
            noWaitlist: '当前没有正在排队的候补记录。',
            waitlistHint: '一旦有同学取消或管理员释放名额，系统将按排队顺序自动为你转正。',
            creditLedgerTitle: '个人信用分变动明细',
            creditLedgerDesc: '按时到场签到奖励 +2 分；无故爽约未签到扣除 -15 分。',
            colReason: '变动原因',
            colChange: '分值变化',
            colBalance: '变动后余额',
            colTime: '记录时间',
            noCreditLogs: '暂无信用分流水记录。',
            toastBooked: '预约成功！已生成专属核销二维码凭证。',
            toastWaitlisted: '已加入 FIFO 候补队列，有空位时将自动转正！',
            toastCancelled: '预约已取消，名额已实时回滚释放。',
        },
        admin: {
            title: '社团与场馆管理员控制台',
            subtitle: '发布 UTM 校园资源、释放名额触发候补自动转正、现场核销签到与违约管理',
            createTitle: '发布新资源与可预约时段',
            fieldType: '资源分类',
            fieldTitle: '资源标题',
            fieldLocation: '校园地点',
            fieldDate: '预约日期',
            fieldStart: '开始时间',
            fieldEnd: '结束时间',
            fieldQuota: '总名额',
            fieldMinCredit: '最低信用要求',
            fieldAttrs: '扩展属性 (JSON)',
            btnCreate: '发布资源',
            creating: '正在发布...',
            inventoryTitle: '实时时段库存监控 (Redis + DB)',
            inventoryHint: '点击「+1 释放名额」可现场演示排队学生自动转正',
            btnRestock: '+1 释放名额',
            qrTitle: '快速扫码核销终端',
            qrPlaceholder: '粘贴学生订单的 QR 凭证码（如 QR-...）',
            btnVerifyQr: '核销签到',
            bookingsTitle: '全校预约订单总览',
            colBookingNo: '预约单号',
            colStudent: '学生学号',
            colResource: '预约资源',
            colSlot: '预约时段',
            colStatus: '当前状态',
            colActions: '管理操作',
            btnCheckIn: '签到 (+2)',
            btnNoShow: '违约 (-15)',
            noBookings: '暂无任何预约订单数据。',
            toastCreated: '新资源与预约时段已成功发布！',
            toastRestocked: '已释放 +1 名额！若有候补学生已自动转正。',
            toastCheckedIn: '核销签到成功，学生信用分 +2。',
            toastNoShow: '已标记为违约失约，学生信用分扣除 -15。',
        },
    },
};