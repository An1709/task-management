export interface Attachment {
  id: string
  task_id: string
  uploaded_by: string
  original_filename: string
  stored_filename: string
  file_url: string
  file_size: number
  content_type: string
  storage_provider: 'MINIO' | 'S3'
  created_at: string
  deleted_at: string | null
}

export interface AttachmentDownload {
  attachment: Attachment
  download_url: string
}

export interface UploadAttachmentInput {
  file: File
  taskId: string
}
