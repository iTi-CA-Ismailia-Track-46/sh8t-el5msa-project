package internals

type IAuthService interface {
	Login(dto *LoginDTO) error
}
