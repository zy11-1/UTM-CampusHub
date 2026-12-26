import { apiClient } from './client';
import {
  ApiResponse,
  BookingItem,
  CreditLogItem,
  RegisterRequest,
  ResourceItem,
  SlotItem,
  TokenResponse,
  UserProfile,
  WaitlistItem
} from '../types/api';

export const authApi = {
  login: async (matricNo: string, password: string) => {
    const res = await apiClient.post<ApiResponse<TokenResponse>>('/auth/login', { matricNo, password });
    return res.data.data;
  },
  register: async (payload: RegisterRequest) => {
    const res = await apiClient.post<ApiResponse<TokenResponse>>('/auth/register', payload);
    return res.data.data;
  },
  me: async () => {
    const res = await apiClient.get<ApiResponse<UserProfile>>('/auth/me');
    return res.data.data;
  },
  logout: async (refreshToken?: string | null) => {
    await apiClient.post('/auth/logout', refreshToken ? { refreshToken } : undefined);
  }
};

export const resourceApi = {
  list: async (type?: string) => {
    const res = await apiClient.get<ApiResponse<ResourceItem[]>>('/resources', {
      params: type && type !== 'ALL' ? { type } : {}
    });
    return res.data.data;
  },
  create: async (payload: {
    resourceType: string;
    title: string;
    location: string;
    maxPerUser: number;
    minCredit: number;
    attributes: Record<string, unknown>;
    slotDate: string;
    startTime: string;
    endTime: string;
    totalQuota: number;
  }) => {
    const res = await apiClient.post<ApiResponse<ResourceItem>>('/resources', payload);
    return res.data.data;
  },
  restockSlot: async (slotId: number, delta = 1) => {
    const res = await apiClient.post<ApiResponse<SlotItem>>(`/resources/slots/${slotId}/restock`, null, {
      params: { delta }
    });
    return res.data.data;
  }
};

export const bookingApi = {
  create: async (slotId: number) => {
    const res = await apiClient.post<ApiResponse<BookingItem>>('/bookings', { slotId });
    return res.data.data;
  },
  joinWaitlist: async (slotId: number) => {
    const res = await apiClient.post<ApiResponse<WaitlistItem>>('/bookings/waitlist', { slotId });
    return res.data.data;
  },
  myBookings: async () => {
    const res = await apiClient.get<ApiResponse<BookingItem[]>>('/bookings/my');
    return res.data.data;
  },
  myWaitlist: async () => {
    const res = await apiClient.get<ApiResponse<WaitlistItem[]>>('/bookings/waitlist/my');
    return res.data.data;
  },
  allBookings: async () => {
    const res = await apiClient.get<ApiResponse<BookingItem[]>>('/bookings/all');
    return res.data.data;
  },
  cancel: async (bookingId: number) => {
    const res = await apiClient.post<ApiResponse<BookingItem>>(`/bookings/${bookingId}/cancel`);
    return res.data.data;
  },
  checkInByQr: async (qrToken: string) => {
    const res = await apiClient.post<ApiResponse<BookingItem>>('/bookings/check-in', { qrToken });
    return res.data.data;
  },
  markNoShow: async (bookingId: number) => {
    const res = await apiClient.post<ApiResponse<BookingItem>>(`/bookings/${bookingId}/no-show`);
    return res.data.data;
  }
};

export const creditApi = {
  myLogs: async () => {
    const res = await apiClient.get<ApiResponse<CreditLogItem[]>>('/credits/my');
    return res.data.data;
  }
};