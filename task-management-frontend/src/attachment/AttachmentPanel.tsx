import { useRef, useState, type ChangeEvent, type FormEvent } from 'react'
import {
  useDeleteAttachmentMutation,
  useGetAttachmentDownloadMutation,
  useGetTaskAttachmentsQuery,
  useUploadAttachmentMutation,
} from './attachmentApi'
import { attachmentErrorMessage } from './attachmentErrors'
import type { Attachment } from './attachment.types'
import './Attachment.css'

interface AttachmentPanelProps {
  canManage: boolean
  taskId: string
}

const MAX_ATTACHMENT_COUNT = 5
const MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024
const ALLOWED_FILE_TYPES: Record<string, string> = {
  '.docx': 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  '.jpg': 'image/jpeg',
  '.pdf': 'application/pdf',
  '.png': 'image/png',
}

function fileExtension(filename: string) {
  const extensionStart = filename.lastIndexOf('.')
  return extensionStart < 0 ? '' : filename.slice(extensionStart).toLowerCase()
}

function validateFile(file: File) {
  if (file.size > MAX_FILE_SIZE_BYTES) {
    return 'Files must be 10 MB or smaller.'
  }

  const extension = fileExtension(file.name)
  const expectedContentType = ALLOWED_FILE_TYPES[extension]
  if (!expectedContentType || (file.type && file.type !== expectedContentType)) {
    return 'Choose a JPG, PNG, PDF, or DOCX file.'
  }

  return null
}

function formatFileSize(bytes: number) {
  if (bytes < 1024) {
    return `${bytes} B`
  }
  if (bytes < 1024 * 1024) {
    return `${Math.round(bytes / 1024)} KB`
  }
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

function formatAttachmentDate(value: string) {
  return new Intl.DateTimeFormat(undefined, { dateStyle: 'medium' }).format(new Date(value))
}

function AttachmentRow({
  attachment,
  canManage,
  deleting,
  downloading,
  onDelete,
  onDownload,
  pendingDelete,
  setPendingDelete,
}: {
  attachment: Attachment
  canManage: boolean
  deleting: boolean
  downloading: boolean
  onDelete: (attachment: Attachment) => void
  onDownload: (attachment: Attachment) => void
  pendingDelete: string | null
  setPendingDelete: (attachmentId: string | null) => void
}) {
  const isConfirmingDelete = pendingDelete === attachment.id

  return (
    <li className="attachment-item">
      <div className="attachment-item-details">
        <button
          className="attachment-name"
          disabled={downloading}
          onClick={() => onDownload(attachment)}
          title={`Download ${attachment.original_filename}`}
          type="button"
        >
          {attachment.original_filename}
        </button>
        <p>
          {formatFileSize(attachment.file_size)} · {attachment.content_type} · Added {formatAttachmentDate(attachment.created_at)}
        </p>
      </div>
      <div className="attachment-item-actions">
        <button
          className="secondary-action"
          disabled={downloading}
          onClick={() => onDownload(attachment)}
          type="button"
        >
          {downloading ? 'Preparing…' : 'Download'}
        </button>
        {canManage ? (
          <button
            aria-expanded={isConfirmingDelete}
            className="attachment-delete-trigger"
            disabled={deleting}
            onClick={() => setPendingDelete(isConfirmingDelete ? null : attachment.id)}
            type="button"
          >
            Delete
          </button>
        ) : null}
      </div>
      {isConfirmingDelete ? (
        <div className="attachment-delete-confirmation" role="alertdialog" aria-label={`Delete ${attachment.original_filename}?`}>
          <p>Delete this file permanently from storage?</p>
          <div>
            <button className="secondary-action" disabled={deleting} onClick={() => setPendingDelete(null)} type="button">
              Cancel
            </button>
            <button className="danger-action" disabled={deleting} onClick={() => onDelete(attachment)} type="button">
              Delete file
            </button>
          </div>
        </div>
      ) : null}
    </li>
  )
}

export function AttachmentPanel({ canManage, taskId }: AttachmentPanelProps) {
  const fileInputRef = useRef<HTMLInputElement>(null)
  const { data: attachments, error, isFetching, refetch } = useGetTaskAttachmentsQuery(taskId)
  const [uploadAttachment, uploadResult] = useUploadAttachmentMutation()
  const [getAttachmentDownload] = useGetAttachmentDownloadMutation()
  const [deleteAttachment, deleteResult] = useDeleteAttachmentMutation()
  const [selectedFile, setSelectedFile] = useState<File | null>(null)
  const [fieldError, setFieldError] = useState<string | null>(null)
  const [actionError, setActionError] = useState<string | null>(null)
  const [feedback, setFeedback] = useState<string | null>(null)
  const [pendingDelete, setPendingDelete] = useState<string | null>(null)
  const [downloadingId, setDownloadingId] = useState<string | null>(null)

  const activeAttachments = attachments ?? []
  const limitReached = activeAttachments.length >= MAX_ATTACHMENT_COUNT
  const inputId = `task-${taskId}-attachment-file`
  const fieldErrorId = `${inputId}-error`

  const resetMessages = () => {
    setActionError(null)
    setFeedback(null)
  }

  const handleFileChange = (event: ChangeEvent<HTMLInputElement>) => {
    resetMessages()
    const file = event.target.files?.[0] ?? null
    setSelectedFile(file)
    setFieldError(file ? validateFile(file) : null)
  }

  const handleUpload = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    resetMessages()

    if (!selectedFile) {
      setFieldError('Choose a file before uploading.')
      return
    }

    const validationError = validateFile(selectedFile)
    if (validationError) {
      setFieldError(validationError)
      return
    }

    if (limitReached) {
      setFieldError('This task already has the maximum of 5 active attachments.')
      return
    }

    try {
      await uploadAttachment({ file: selectedFile, taskId }).unwrap()
      setSelectedFile(null)
      setFieldError(null)
      if (fileInputRef.current) {
        fileInputRef.current.value = ''
      }
      setFeedback('Attachment uploaded.')
    } catch (uploadError) {
      setActionError(attachmentErrorMessage(uploadError))
    }
  }

  const handleDownload = async (attachment: Attachment) => {
    resetMessages()
    setDownloadingId(attachment.id)
    try {
      const { download_url: downloadUrl } = await getAttachmentDownload(attachment.id).unwrap()
      const link = document.createElement('a')
      link.href = downloadUrl
      link.rel = 'noreferrer'
      link.target = '_blank'
      document.body.append(link)
      link.click()
      link.remove()
    } catch (downloadError) {
      setActionError(attachmentErrorMessage(downloadError))
    } finally {
      setDownloadingId(null)
    }
  }

  const handleDelete = async (attachment: Attachment) => {
    resetMessages()
    try {
      await deleteAttachment({ attachmentId: attachment.id, taskId }).unwrap()
      setPendingDelete(null)
      setFeedback('Attachment deleted.')
    } catch (deleteError) {
      setActionError(attachmentErrorMessage(deleteError))
    }
  }

  return (
    <section className="attachment-panel" aria-labelledby={`task-${taskId}-attachments-title`}>
      <div className="attachment-panel-heading">
        <div>
          <h3 id={`task-${taskId}-attachments-title`}>Attachments</h3>
          <p>{activeAttachments.length} of {MAX_ATTACHMENT_COUNT} active files</p>
        </div>
        {!canManage ? <p className="attachment-readonly-note">You can download shared files.</p> : null}
      </div>

      {canManage && attachments !== undefined ? (
        <form className="attachment-upload-form" onSubmit={(event) => void handleUpload(event)}>
          <label htmlFor={inputId}>Add a file</label>
          <div className="attachment-upload-controls">
            <input
              accept=".jpg,.png,.pdf,.docx,image/jpeg,image/png,application/pdf,application/vnd.openxmlformats-officedocument.wordprocessingml.document"
              aria-describedby={fieldError ? fieldErrorId : undefined}
              aria-invalid={Boolean(fieldError)}
              disabled={limitReached || uploadResult.isLoading}
              id={inputId}
              onChange={handleFileChange}
              ref={fileInputRef}
              type="file"
            />
            <button className="secondary-action" disabled={limitReached || uploadResult.isLoading} type="submit">
              {uploadResult.isLoading ? 'Uploading…' : 'Upload file'}
            </button>
          </div>
          <p className="attachment-upload-hint">JPG, PNG, PDF, or DOCX · maximum 10 MB</p>
          {fieldError ? <p className="attachment-field-error" id={fieldErrorId} role="alert">{fieldError}</p> : null}
          {limitReached ? <p className="attachment-limit-note" role="status">Remove an active attachment before uploading another file.</p> : null}
        </form>
      ) : null}

      {feedback ? <p className="attachment-feedback" role="status">{feedback}</p> : null}
      {actionError ? <p aria-live="assertive" className="attachment-action-error" role="alert">{actionError}</p> : null}

      {isFetching && !attachments ? (
        <div aria-busy="true" aria-label="Loading attachments" className="attachment-list-skeleton">
          <div />
          <div />
        </div>
      ) : null}

      {error && !attachments ? (
        <div className="attachment-load-error" role="alert">
          <p>{attachmentErrorMessage(error)}</p>
          <button className="secondary-action" onClick={() => void refetch()} type="button">Try again</button>
        </div>
      ) : null}

      {!isFetching && !error && activeAttachments.length === 0 ? (
        <p className="attachment-empty-state">No attachments have been added to this task.</p>
      ) : null}

      {activeAttachments.length > 0 ? (
        <ul className="attachment-list" aria-label="Task attachments">
          {activeAttachments.map((attachment) => (
            <AttachmentRow
              attachment={attachment}
              canManage={canManage}
              deleting={deleteResult.isLoading}
              downloading={downloadingId === attachment.id}
              key={attachment.id}
              onDelete={(target) => void handleDelete(target)}
              onDownload={(target) => void handleDownload(target)}
              pendingDelete={pendingDelete}
              setPendingDelete={setPendingDelete}
            />
          ))}
        </ul>
      ) : null}

      {deleteResult.isLoading ? <p className="attachment-operation-note" role="status">Deleting attachment…</p> : null}
    </section>
  )
}
