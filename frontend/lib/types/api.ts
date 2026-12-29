// TypeScript interfaces matching the FoodWise Spring Boot backend DTOs.
// Do not invent fields; keep aligned with backend/src/main/java/com/foodwise/backend/.

export interface ApiResponse<T> {
  success: boolean
  message: string
  data: T | null
  errors: Record<string, string> | null
}

export interface CoreErrorResponse {
  timestamp: string
  status: number
  code: string
  message: string
  details?: {
    fields?: Record<string, string>
    [key: string]: unknown
  } | null
}

export type OrganizationType =
  | 'RESTAURANT'
  | 'CATERING'
  | 'BANQUET_HALL'
  | 'EVENT_ORGANIZER'
  | 'OTHER'

export interface OrganizationRequest {
  organizationName: string
  organizationType: OrganizationType
  addressLine: string
  city: string
  state?: string
  postalCode?: string
  country: string
}

export interface RegisterRequest {
  fullName: string
  email: string
  password: string
  organization: OrganizationRequest
}

export interface OrganizationResponse {
  id: number
  organizationName: string
  organizationType: OrganizationType
  addressLine: string
  city: string
  state?: string | null
  postalCode?: string | null
  country: string
}

export interface RegisterResponse {
  id: number
  fullName: string
  email: string
  organization: OrganizationResponse
  createdAt: string
}

export interface LoginRequest {
  email: string
  password: string
}

export interface AuthUser {
  id: number
  fullName: string
  email: string
  organizationId: number
  organizationName?: string
}

export interface AuthResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: AuthUser
}

// --- Dishes ---
export type DishCategory = 'MAIN_COURSE'
export type FoodType = 'VEG' | 'NON_VEG' | 'VEGAN' | 'EGGETARIAN' | 'JAIN'
export type CanonicalUnit = 'KG' | 'L' | 'PIECE'

export interface CreateDishRequest {
  name: string
  category?: DishCategory
  foodType: FoodType
  tasteTags?: string[]
  defaultUnit: CanonicalUnit
  standardPortionQty?: number
  description?: string
}

export interface UpdateDishRequest extends CreateDishRequest {
  active: boolean
}

export interface DishResponse {
  id: number
  name: string
  category: DishCategory
  foodType: FoodType
  tasteTags: string[]
  defaultUnit: CanonicalUnit
  standardPortionQty: number | null
  description: string | null
  active: boolean
}

// --- Events ---
export type EventType =
  | 'WEDDING'
  | 'RECEPTION'
  | 'CORPORATE'
  | 'BIRTHDAY'
  | 'FESTIVAL'
  | 'CONFERENCE'
  | 'COMMUNITY_FEAST'
  | 'OTHER'

export type MealType = 'BREAKFAST' | 'LUNCH' | 'DINNER' | 'SNACKS' | 'HIGH_TEA' | 'ALL_DAY'
export type ServingStyle = 'BUFFET' | 'PLATED' | 'FAMILY_STYLE' | 'LIVE_COUNTER' | 'PACKED' | 'MIXED'
export type EventStatus = 'PLANNED' | 'PREDICTED' | 'COMPLETED' | 'CANCELLED'
export type DishServingStatus = 'PLANNED' | 'SERVED' | 'NOT_SERVED' | 'CANCELLED'

export interface OtherCategoryCountsDto {
  starterCount: number
  dessertCount: number
  beverageCount: number
  saladCount: number
  accompanimentCount: number
  otherCount: number
}

export interface EventUpsertRequest {
  name: string
  eventDate: string // YYYY-MM-DD
  eventType: EventType
  mealType: MealType
  servingStyle: ServingStyle
  isFestivalOrHoliday: boolean
  expectedGuestCount: number
  notes?: string
  plannedOtherCategoryCounts: OtherCategoryCountsDto
}

export interface EventDishSummary {
  eventDishId: number
  dishId: number
  dishName?: string
  unit: CanonicalUnit
  plannedPortionQty?: number | null
  servingStatus: DishServingStatus
  unplanned?: boolean
  addedAfterPrediction?: boolean
  notes?: string | null
}

export interface EventSummaryResponse {
  id: number
  name: string
  eventDate: string
  expectedGuestCount: number
  status: EventStatus
}

export interface EventPageResponse {
  page: number
  size: number
  totalElements: number
  totalPages: number
  content: EventSummaryResponse[]
}

export interface EventDetailResponse {
  id: number
  name: string
  eventDate: string
  eventType: EventType
  mealType: MealType
  servingStyle: ServingStyle
  isFestivalOrHoliday: boolean
  expectedGuestCount: number
  actualGuestCount: number | null
  status: EventStatus
  notes: string | null
  mainCourseDishes: EventDishSummary[]
  plannedOtherCategoryCounts: OtherCategoryCountsDto
  actualOtherCategoryCounts: OtherCategoryCountsDto | null
  feedbackRevision: number
  feedbackPredictionId: number | null
}

export interface AddEventDishItem {
  dishId: number
  plannedPortionQty?: number
  notes?: string
  unplanned?: boolean
  unit?: CanonicalUnit
}

export interface AddEventDishesRequest {
  dishes: AddEventDishItem[]
}

export interface AddEventDishesResponse {
  eventId: number
  added: Array<{
    eventDishId: number
    dishId: number
    unit: CanonicalUnit
    servingStatus: DishServingStatus
    unplanned: boolean
    addedAfterPrediction: boolean
  }>
}

export interface RemoveEventDishResponse {
  eventId: number
  eventDishId: number
  outcome: string
}

// --- Predictions ---
export type ConfidenceLevel = 'LOW' | 'MEDIUM' | 'HIGH'
export type PredictionStatus = 'SUCCESS' | 'FAILED' | 'PENDING'

export interface PredictionItemResponse {
  predictionItemId: number
  eventDishId: number
  dishId: number
  estimatedConsumption: number
  unit: CanonicalUnit
  confidence: ConfidenceLevel
  reasoning: string
  assumptions: string[]
}

export interface PredictionResponse {
  id: number
  eventId: number
  version: number
  isLatest: boolean
  status: PredictionStatus
  stale: boolean
  predictionBasis: string
  historicalRecordsUsed: number
  expectedGuestCount: number
  overallConfidence: ConfidenceLevel
  modelName: string
  promptVersion: string
  generatedAt: string
  items: PredictionItemResponse[]
}

// --- Feedback ---
export interface FeedbackDishOutcomeRequest {
  eventDishId: number
  servingStatus?: DishServingStatus
  unit?: CanonicalUnit
  preparedQuantity?: number | null
  actualConsumedQuantity?: number | null
  leftoverQuantity?: number | null
  outcomeNotes?: string | null
}

export interface FeedbackPatchRequest {
  expectedFeedbackRevision: number
  predictionId?: number | null
  actualGuestCount?: number | null
  actualOtherCategoryCounts?: OtherCategoryCountsDto | null
  feedbackNotes?: string | null
  dishOutcomes?: FeedbackDishOutcomeRequest[]
}

export interface FeedbackResponse {
  eventId: number
  status: EventStatus
  feedbackRevision: number
  feedbackPredictionId: number | null
  actualGuestCount: number | null
  actualOtherCategoryCounts: OtherCategoryCountsDto | null
  feedbackSubmittedAt: string | null
  feedbackNotes: string | null
  dishOutcomes: Array<{
    eventDishId: number
    dishId?: number
    dishName?: string
    servingStatus: DishServingStatus
    unit: CanonicalUnit
    preparedQuantity: number | null
    actualConsumedQuantity: number | null
    leftoverQuantity: number | null
    outcomeNotes: string | null
  }>
  revisionHistory: Array<Record<string, unknown>>
}

// --- Historical Records ---
export interface HistoricalRecordDto {
  id: number
  eventId: number
  eventDate: string
  eventType?: EventType
  mealType?: MealType
  servingStyle?: ServingStyle
  dishId: number
  dishName?: string
  unit: CanonicalUnit
  actualGuestCount: number | null
  preparedQuantity: number | null
  actualConsumedQuantity: number | null
  leftoverQuantity: number | null
  unaccountedQuantity?: number | null
  predictionId?: number | null
  mlEligible?: boolean
  [key: string]: unknown
}

export interface HistoricalRecordPageResponse {
  page: number
  size: number
  totalElements: number
  content: HistoricalRecordDto[]
}
