"""Вспомогательные алгоритмы: сортировка, поиск и фильтрация заказов."""

from bisect import bisect_left


def sort_orders_by_due(orders: dict) -> list[str]:
    """Номера заказов по возрастанию срока (при равенстве — по номеру)."""
    return sorted(orders, key=lambda oid: (orders[oid]["due"], oid))


def find_order(sorted_ids: list[str], order_id: str) -> int:
    """Бинарный поиск номера в отсортированном списке; -1, если нет."""
    pos = bisect_left(sorted_ids, order_id)
    if pos < len(sorted_ids) and sorted_ids[pos] == order_id:
        return pos
    return -1


def filter_by_status(orders: dict, statuses: set[str]) -> list[str]:
    """Заказы, статус которых входит в множество statuses."""
    return [oid for oid, info in orders.items() if info["status"] in statuses]
