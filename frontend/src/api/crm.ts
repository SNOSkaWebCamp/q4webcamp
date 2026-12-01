import { getAccessToken } from "./session";

export type BookingStatus = "PENDING" | "CONFIRMED" | "CHECKED_IN" | "CHECKED_OUT" | "CANCELLED";
export type PetType = "CAT" | "DOG";
export interface TimelineBooking {
  id: number;
  petName: string;
  checkInDate: string;
  checkOutDate: string;
  status: BookingStatus;
}

export interface TimelineBox {
  id: number;
  name: string;
  size: "S" | "M" | "L";
  isActive: boolean;
  bookings: TimelineBooking[];
}

export interface TimelineResponse {
  boxes: TimelineBox[];
}

export interface DashboardGuest {
  bookingId: number;
  petId: number;
  petName: string;
  petType: PetType;
  breed: string | null;
  boxName: string | null;
  boxSize: string | null;
  bookingStatus: BookingStatus;
  checkInDate: string;
  checkOutDate: string;
  ownerName: string;
  ownerPhone: string;
  ownerComment: string | null;
  dietRestrictions: string | null;
  careInstructions: string | null;
}

export interface DashboardResponse {
  date: string;
  summary: {
    total: number;
    arrivals: number;
    departures: number;
    underCare: number;
  };
  guests: DashboardGuest[];
}

interface ApiError {
  message?: string;
}

export async function getTimeline(from: string, to: string): Promise<TimelineResponse> {
  const token = getAccessToken();
  const response = await fetch(`/api/v1/timeline?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`, {
    headers: {
      Accept: "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
  });

  const data = await response.json().catch(() => ({})) as TimelineResponse & ApiError;
  if (!response.ok) {
    throw new Error(data.message || "Не удалось загрузить таймлайн.");
  }
  return data;
}

export async function getDashboard(date: string): Promise<DashboardResponse> {
  const token = getAccessToken();
  const response = await fetch(`/api/v1/dashboard/guests?date=${encodeURIComponent(date)}`, {
    headers: {
      Accept: "application/json",
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
  });

  const data = await response.json().catch(() => ({})) as DashboardResponse & ApiError;
  if (!response.ok) {
    throw new Error(data.message || "Не удалось загрузить дашборд.");
  }
  return data;
}
