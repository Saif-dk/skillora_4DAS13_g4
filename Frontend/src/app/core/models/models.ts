export type UserRole = 'STUDENT' | 'TEACHER' | 'ADMIN';
export type UserStatus = 'ACTIVE' | 'INACTIVE' | 'DELETION_PENDING';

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

export interface AdminUpdateUserRequest {
  firstName: string;
  lastName: string;
  role: 'STUDENT' | 'TEACHER';
}

export interface UpdateProfileRequest {
  firstName: string;
  lastName: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface NavItem {
  label: string;
  icon: string;
  route: string;
  badge?: string;
  badgeWarn?: boolean;
}

// ---------- Courses ----------
export type CourseStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED';
export type ResourceType = 'PDF' | 'VIDEO' | 'DOCUMENT' | 'LINK';

export interface CourseSummary {
  id: number;
  title: string;
  category?: string;
  level?: string;
  status: CourseStatus;
  price?: number;
  teacherId?: number;
  createdAt?: string;
}

export interface ResourceItem {
  id: number;
  courseId?: number;
  lessonId?: number;
  name: string;
  type: ResourceType;
  url: string;
  size?: string;
  createdAt?: string;
}

export interface LessonItem {
  id: number;
  courseId: number;
  title: string;
  content?: string;
  position: number;
  createdAt?: string;
  updatedAt?: string;
  resources: ResourceItem[];
}

export interface CourseDetail {
  id: number;
  title: string;
  description?: string;
  category?: string;
  level?: string;
  status: CourseStatus;
  price?: number;
  currency?: string;
  teacherId?: number;
  createdAt?: string;
  updatedAt?: string;
  lessons: LessonItem[];
  resources: ResourceItem[];
}

export interface CourseRequest {
  title: string;
  description?: string;
  category?: string;
  level?: string;
  status?: CourseStatus;
  price?: number;
  currency?: string;
}

export interface LessonRequest {
  title: string;
  content?: string;
  position: number;
}

export interface ResourceRequest {
  courseId?: number;
  lessonId?: number;
  name: string;
  type: ResourceType;
  url: string;
  size?: string;
}

// ---------- Classes, Enrollments, Sessions ----------
export type SessionStatus = 'PLANNED' | 'COMPLETED' | 'CANCELLED';
export type EnrollmentStatus = 'PENDING_PAYMENT' | 'ACTIVE' | 'CANCELLED';

export interface ClassSession {
  id: number;
  classroomId: number;
  title: string;
  startDate: string;
  endDate: string;
  meetingLink?: string;
  status: SessionStatus;
}

export interface Classroom {
  id: number;
  name: string;
  description?: string;
  courseId: string;
  instructorId: string;
  capacity: number;
  status: string;
  sessions?: ClassSession[];
}

export interface ClassroomRequest {
  name: string;
  description?: string;
  courseId: string;
  instructorId: string;
  capacity: number;
}

export interface SessionRequest {
  title: string;
  startDate: string;
  endDate: string;
  meetingLink?: string;
}

export interface Enrollment {
  id: number;
  classroomId: number;
  studentId: string;
  enrolledAt: string;
  status: EnrollmentStatus;
}

// ---------- Payments, Invoices, Refunds ----------
export type PaymentMethod = 'CARD' | 'BANK_TRANSFER';
export type PaymentStatus = 'PENDING' | 'SUCCESS' | 'FAILED' | 'PARTIALLY_REFUNDED' | 'REFUNDED';
export type RefundStatus = 'REQUESTED' | 'COMPLETED' | 'REJECTED' | 'FAILED';
export type InvoiceStatus = 'PAID' | 'REFUNDED';

export interface InitiatePaymentRequest {
  courseId: string;
  enrollmentId: string;
  amount: number;
  currency?: string;
  paymentMethod: PaymentMethod;
}

export interface PaymentRecord {
  id: number;
  courseId: string;
  courseTitle?: string;
  enrollmentId: string;
  studentId: string;
  amount: number;
  refundedAmount?: number;
  currency: string;
  paymentMethod: PaymentMethod;
  status: PaymentStatus;
  failureReason?: string;
  invoiceId?: number | null;
  createdAt: string;
  paymentDate?: string | null;
}

export interface PaymentStatusInfo {
  id: number;
  status: PaymentStatus;
  updatedAt: string;
}

export interface InvoiceRecord {
  id: number;
  invoiceNumber: string;
  paymentId: number;
  studentId: string;
  description?: string;
  amount: number;
  currency: string;
  status: InvoiceStatus;
  issueDate: string;
}

export interface RefundRequestPayload {
  amount?: number;
  reason: string;
}

export interface RefundRecord {
  id: number;
  paymentId: number;
  amount: number;
  reason: string;
  status: RefundStatus;
  requestedBy: string;
  requestedAt: string;
  decidedBy?: string | null;
  decisionReason?: string | null;
  decidedAt?: string | null;
  refundDate?: string | null;
  paymentStatus?: PaymentStatus;
  totalRefunded?: number;
}

// ---------- Exams ----------
export type ExamStatus = 'BROUILLON' | 'PUBLIE';

export interface Exam {
  id: string;
  titre: string;
  description?: string;
  dateExamen: string;
  duree: number;
  noteTotale: number;
  statut: ExamStatus;
  courseId: string;
  teacherId: string;
}

export interface ExamRequest {
  titre: string;
  description?: string;
  dateExamen: string;
  duree: number;
  courseId: string;
  teacherId: string;
}

export interface ExamQuestion {
  id: string;
  enonce: string;
  typeQuestion: string;
  optionA: string;
  optionB: string;
  optionC?: string;
  optionD?: string;
  bonneReponse?: 'A' | 'B' | 'C' | 'D';
  points: number;
  examenId: string;
}

export interface ExamQuestionRequest {
  enonce: string;
  typeQuestion: string;
  optionA: string;
  optionB: string;
  optionC?: string;
  optionD?: string;
  bonneReponse: 'A' | 'B' | 'C' | 'D';
  points: number;
}

// ---------- Forum ----------
export interface ForumCategory {
  id: string;
  name: string;
  description?: string;
}

export interface ForumPost {
  id: string;
  title: string;
  content: string;
  classId: number;
  categoryId: string;
  categoryName?: string;
  authorId: string;
  authorEmail: string;
  authorRole: string;
  pinned: boolean;
  locked: boolean;
  likesCount: number;
  likedByMe: boolean;
  commentCount: number;
  createdAt: string;
  updatedAt?: string;
}

export interface ForumComment {
  id: string;
  postId: string;
  content: string;
  authorId: string;
  authorEmail: string;
  authorRole: string;
  createdAt: string;
  updatedAt?: string;
}

export interface CreatePostRequest {
  title: string;
  content: string;
  classId: number;
  categoryId: string;
}

export interface UpdatePostRequest {
  title: string;
  content: string;
}

export interface LikeResponse {
  likesCount: number;
  likedByMe: boolean;
}

// ---------- Complaints ----------
export type ComplaintStatus = 'OPEN' | 'IN_PROGRESS' | 'ACCEPTED' | 'REJECTED';

export interface ComplaintCategory {
  id: string;
  libelle: string;
}

export interface ComplaintReply {
  id: string;
  senderId: string;
  senderRole: string;
  content: string;
  createdAt: string;
}

export interface Complaint {
  id: string;
  reference: string;
  requesterId: string;
  courseId?: number | null;
  paymentId?: number | null;
  subject: string;
  description: string;
  category: string;
  status: ComplaintStatus;
  assignedAdminId?: string | null;
  createdAt: string;
  updatedAt?: string;
  replies?: ComplaintReply[];
}

export interface CreateComplaintRequest {
  subject: string;
  description: string;
  categoryId: string;
  courseId?: number | null;
  paymentId?: number | null;
}

export interface UpdateComplaintRequest {
  subject: string;
  description: string;
  categoryId: string;
}

export interface ComplaintStats {
  total: number;
  byStatus: Record<string, number>;
  byCategory: Record<string, number>;
}
