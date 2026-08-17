export interface ApiSuccessResponse<T> {
  success: true
  message: string
  data: T
}

export interface FieldError {
  field: string
  code: string
  message: string
}

export interface ApiErrorDetails {
  field_errors?: FieldError[]
  [key: string]: unknown
}

export interface ApiErrorResponse {
  success: false
  code: string
  message: string
  details: ApiErrorDetails
  timestamp?: string
  path?: string
  request_id?: string
}

export class ApiClientError extends Error {
  readonly code: string
  readonly status: number
  readonly details: ApiErrorDetails

  constructor({
    code,
    message,
    status,
    details = {},
    requestId,
  }: {
    code: string
    message: string
    status: number
    details?: ApiErrorDetails
    requestId?: string
  }) {
    super(message)
    this.name = 'ApiClientError'
    this.code = code
    this.status = status
    this.details = details
    this.requestId = requestId
  }

  readonly requestId?: string
}
