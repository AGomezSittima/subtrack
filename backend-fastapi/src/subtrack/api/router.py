from fastapi import APIRouter

from subtrack.api import admin, catalog, health, prices, settings, subscriptions

API_PREFIX = "/api/v1"


def api_router(*, test_mode: bool) -> APIRouter:
    router = APIRouter(prefix=API_PREFIX)
    router.include_router(health.router)
    router.include_router(catalog.router)
    router.include_router(subscriptions.router)
    router.include_router(prices.router)
    router.include_router(settings.router)
    if test_mode:
        router.include_router(admin.router)
    return router
