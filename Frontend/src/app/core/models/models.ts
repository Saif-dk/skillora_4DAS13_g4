export type UserRole = 'STUDENT' | 'TEACHER' | 'ADMIN';

export interface UserProfile {
  id: string;
  firstName: string;
  lastName: string;
  email: string;
  role: UserRole;
  status?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  user: UserProfile;
}

export interface ApiPage<T> {
  content?: T[];
  items?: T[];
  totalElements?: number;
  totalPages?: number;
  page?: number;
  size?: number;
  [key: string]: unknown;
}

export interface NavItem {
  label: string;
  icon: string;
  section: string;
}
