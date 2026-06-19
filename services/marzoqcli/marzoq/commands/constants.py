from enum import StrEnum


class ServiceChoices(StrEnum):
    AUTH = "auth"
    CRUD = "crud"
    FRONTEND = "frontend"
    GITHUB = "github"
    MOMIJI = "momiji"
    TERMINAL = "terminal"
    ALL = "all"


AllServices: list[ServiceChoices] = [
    ServiceChoices.AUTH,
    ServiceChoices.CRUD,
    ServiceChoices.FRONTEND,
    ServiceChoices.GITHUB,
    ServiceChoices.MOMIJI,
    ServiceChoices.TERMINAL,
]


def exclude(
    items: list[ServiceChoices], excluded: list[ServiceChoices]
) -> list[ServiceChoices]:
    return [s for s in items if s not in excluded]
