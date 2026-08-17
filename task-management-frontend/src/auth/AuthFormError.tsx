interface AuthFormErrorProps {
  message: string
  requestId?: string
}

export function AuthFormError({ message, requestId }: AuthFormErrorProps) {
  return (
    <div className="form-alert" role="alert">
      <p>{message}</p>
      {requestId ? <small>Support reference: {requestId}</small> : null}
    </div>
  )
}
