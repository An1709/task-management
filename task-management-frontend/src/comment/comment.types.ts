export interface CommentMention {
  user_id: string
  full_name: string
  avatar_url: string | null
}

export interface Comment {
  id: string
  task_id: string
  author_id: string
  parent_comment_id: string | null
  content: string
  created_at: string
  updated_at: string
  deleted_at: string | null
  mentions: CommentMention[]
  replies?: Comment[]
}

export interface CommentPage {
  start_at: number
  max_results: number
  total: number
  is_last: boolean
  items: Comment[]
}

export interface CommentListParams {
  taskId: string
  start_at: number
  max_results: number
}

export interface CreateCommentInput {
  content: string
  mentioned_user_ids: string[]
  parent_comment_id?: string
  taskId: string
}

export interface UpdateCommentInput {
  commentId: string
  content: string
  mentioned_user_ids: string[]
  taskId: string
}
