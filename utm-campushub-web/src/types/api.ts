export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T;
  timestamp: string;
  traceId: string;
}

export interface RegisterRequest {
  matricNo: string;
  email: string;
  fullName: string;
  password: string;
}

export interface UserProfile {
  id: number;
  matricNo: string;
  email: string;
  fullName: string;
  role: 'STUDENT' | 'CLUB_ADMIN' | 'SUPER_ADMIN';
  clubId: number | null;
  creditScore: number;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  expiresInMs: number;
  user: UserProfile;
}

export interface SlotItem {
  id: number;
  slotDate: string;
  startTime: string;
  endTime: string;
  totalQuota: number;
  availableQuota: number;
}

export interface ResourceItem {
  id: number;
  clubId: number | null;
  resourceType: 'VENUE' | 'EQUIPMENT' | 'EVENT' | 'CARPOOL';
  title: string;
  location: string;
  maxPerUser: number;
  minCredit: number;
  attributes: Record<string, unknown>;
  status: string;
  slots: SlotItem[];
}

export interface BookingItem {
  id: number;
  bookingNo: string;
  userId: number;
  userMatricNo: string;
  resourceId: number;
  resourceTitle: string;
  resourceLocation: string;
  slotId: number;
  slotDate: string;
  startTime: string;
  endTime: string;
  status: 'CONFIRMED' | 'CHECKED_IN' | 'CANCELLED' | 'NO_SHOW';
  qrToken: string;
  checkedInAt: string | null;
  createdAt: string;
}

export interface WaitlistItem {
  id: number;
  slotId: number;
  resourceTitle: string;
  slotDate: string;
  startTime: string;
  endTime: string;
  status: 'WAITING' | 'PROMOTED' | 'EXPIRED' | 'CANCELLED';
  createdAt: string;
}

export interface CreditLogItem {
  id: number;
  userId: number;
  bookingId: number | null;
  delta: number;
  balanceAfter: number;
  reason: string;
  createdAt: string;
}
