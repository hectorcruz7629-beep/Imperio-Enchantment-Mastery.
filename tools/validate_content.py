#!/usr/bin/env python3
"""Validate Imperio's built-in item tags and example datapack/resource-pack JSON."""

from __future__ import annotations

import json
import re
import sys
from collections import Counter
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[1]
RESOURCE_ID = re.compile(r"^[a-z0-9_.-]+:[a-z0-9/._-]+$")
ALLOWED_CATEGORIES = {"sword", "armor", "bow", "tool"}
ALLOWED_NODE_KINDS = {"normal", "exclusive", "special"}
ALLOWED_REQUIREMENTS = {
    "node_unlocked", "boss_defeated", "item", "item_tag", "player_level", "world_flag"
}
ALLOWED_EFFECTS = {
    "unlock_enchantment", "attribute_modifier", "unlock_tree", "ability", "damage_modifier"
}
ERRORS: list[str] = []


def error(path: Path, message: str) -> None:
    ERRORS.append(f"{path.relative_to(ROOT)}: {message}")


def is_resource_id(value: Any) -> bool:
    return isinstance(value, str) and RESOURCE_ID.fullmatch(value) is not None


def is_int(value: Any) -> bool:
    return isinstance(value, int) and not isinstance(value, bool)


def validate_item_tag(path: Path, data: Any) -> None:
    if not isinstance(data, dict):
        error(path, "item tag root must be an object")
        return
    if not isinstance(data.get("replace"), bool):
        error(path, "'replace' must be a boolean")

    values = data.get("values")
    if not isinstance(values, list):
        error(path, "'values' must be an array")
        return

    seen: set[str] = set()
    for index, entry in enumerate(values):
        if isinstance(entry, str):
            item_id = entry
        elif isinstance(entry, dict) and isinstance(entry.get("id"), str):
            item_id = entry["id"]
        else:
            error(path, f"values[{index}] must be a resource ID string or tag entry object")
            continue

        if not is_resource_id(item_id):
            error(path, f"values[{index}] has invalid resource ID '{item_id}'")
        if item_id in seen:
            error(path, f"duplicate tag entry '{item_id}'")
        seen.add(item_id)


def validate_tree(path: Path, data: Any) -> None:
    if not isinstance(data, dict):
        error(path, "tree root must be an object")
        return

    if not is_int(data.get("schema_version")) or data["schema_version"] != 1:
        error(path, "'schema_version' must be integer 1")

    parts = path.parts
    try:
        data_index = parts.index("data")
        namespace = parts[data_index + 1]
    except (ValueError, IndexError):
        error(path, "tree file must be inside data/<namespace>/imperio/skill_trees/")
        return

    expected_tree_id = f"{namespace}:{path.stem}"
    if data.get("id") != expected_tree_id:
        error(path, f"'id' must match resource ID '{expected_tree_id}'")
    if data.get("category") not in ALLOWED_CATEGORIES:
        error(path, f"'category' must be one of {sorted(ALLOWED_CATEGORIES)}")

    nodes = data.get("nodes")
    if not isinstance(nodes, list) or not nodes:
        error(path, "'nodes' must be a non-empty array")
        return

    node_by_id: dict[str, dict[str, Any]] = {}
    choice_kinds: dict[str, Counter[str]] = {}

    for index, node in enumerate(nodes):
        prefix = f"nodes[{index}]"
        if not isinstance(node, dict):
            error(path, f"{prefix} must be an object")
            continue

        node_id = node.get("id")
        if not is_resource_id(node_id):
            error(path, f"{prefix}.id must be a namespaced resource ID")
            continue
        if node_id in node_by_id:
            error(path, f"duplicate node ID '{node_id}'")
            continue
        node_by_id[node_id] = node

        if node.get("kind") not in ALLOWED_NODE_KINDS:
            error(path, f"{prefix}.kind must be one of {sorted(ALLOWED_NODE_KINDS)}")
        for key in ("title", "description"):
            if not isinstance(node.get(key), str) or not node[key].strip():
                error(path, f"{prefix}.{key} must be a non-empty translation key")
        if not is_resource_id(node.get("icon")):
            error(path, f"{prefix}.icon must be a resource location")

        cost = node.get("cost")
        if not isinstance(cost, dict):
            error(path, f"{prefix}.cost must be an object")
        else:
            for key in ("mastery_xp", "mastery_level"):
                if not is_int(cost.get(key)) or cost[key] < 0:
                    error(path, f"{prefix}.cost.{key} must be a non-negative integer")

        kind = node.get("kind")
        if kind in {"exclusive", "special"}:
            group = node.get("choice_group")
            if not is_resource_id(group):
                error(path, f"{prefix}.choice_group must be a resource location")
            else:
                choice_kinds.setdefault(group, Counter())[kind] += 1

        requirements = node.get("requirements", [])
        if not isinstance(requirements, list):
            error(path, f"{prefix}.requirements must be an array")
        else:
            for req_index, req in enumerate(requirements):
                if not isinstance(req, dict):
                    error(path, f"{prefix}.requirements[{req_index}] must be an object")
                    continue
                if req.get("type") not in ALLOWED_REQUIREMENTS:
                    error(path, f"{prefix}.requirements[{req_index}] has unsupported type")

        effects = node.get("effects", [])
        if not isinstance(effects, list):
            error(path, f"{prefix}.effects must be an array")
        else:
            for effect_index, effect in enumerate(effects):
                effect_prefix = f"{prefix}.effects[{effect_index}]"
                if not isinstance(effect, dict):
                    error(path, f"{effect_prefix} must be an object")
                    continue
                effect_type = effect.get("type")
                if effect_type not in ALLOWED_EFFECTS:
                    error(path, f"{effect_prefix} has unsupported type")
                if effect_type == "unlock_enchantment":
                    if not is_resource_id(effect.get("enchantment")):
                        error(path, f"{effect_prefix}.enchantment must be a resource location")
                    if not is_int(effect.get("level")) or effect["level"] < 1:
                        error(path, f"{effect_prefix}.level must be a positive integer")
                elif effect_type == "attribute_modifier":
                    if not is_resource_id(effect.get("attribute")):
                        error(path, f"{effect_prefix}.attribute must be a resource location")
                    amount = effect.get("amount")
                    if not isinstance(amount, (int, float)) or isinstance(amount, bool):
                        error(path, f"{effect_prefix}.amount must be numeric")
                    if effect.get("operation") not in {"add", "multiply_base", "multiply_total"}:
                        error(path, f"{effect_prefix}.operation is unsupported")

    for group, counts in choice_kinds.items():
        if counts["exclusive"] and counts["special"]:
            error(path, f"choice group '{group}' mixes exclusive and special node kinds")
        if counts["exclusive"] and counts["exclusive"] < 2:
            error(path, f"exclusive group '{group}' must contain at least two nodes")
        if counts["special"] and counts["special"] != 2:
            error(path, f"special group '{group}' must contain exactly two nodes")

    connections = data.get("connections", [])
    if not isinstance(connections, list):
        error(path, "'connections' must be an array")
        return

    seen_edges: set[tuple[str, str]] = set()
    for index, edge in enumerate(connections):
        if not isinstance(edge, dict):
            error(path, f"connections[{index}] must be an object")
            continue
        source = edge.get("from")
        target = edge.get("to")
        if not is_resource_id(source) or source not in node_by_id:
            error(path, f"connections[{index}] references missing/invalid source node '{source}'")
        if not is_resource_id(target) or target not in node_by_id:
            error(path, f"connections[{index}] references missing/invalid target node '{target}'")
        if source == target:
            error(path, f"connections[{index}] cannot connect a node to itself")
        if is_resource_id(source) and is_resource_id(target):
            key = (source, target)
            if key in seen_edges:
                error(path, f"duplicate connection '{source} -> {target}'")
            seen_edges.add(key)



def validate_enchantment_catalog(path: Path, data: Any, decoded: dict[Path, Any]) -> None:
    if not isinstance(data, dict):
        error(path, "enchantment catalogue root must be an object")
        return
    if data.get("schema_version") != 1:
        error(path, "'schema_version' must be integer 1")
    entries = data.get("entries")
    if not isinstance(entries, list):
        error(path, "'entries' must be an array")
        return

    seen: set[str] = set()
    counts: Counter[str] = Counter()
    spanish_path = ROOT / "src/main/resources/assets/imperio_enchantment_mastery/lang/es_mx.json"
    english_path = ROOT / "src/main/resources/assets/imperio_enchantment_mastery/lang/en_us.json"
    spanish = decoded.get(spanish_path, {})
    english = decoded.get(english_path, {})

    for index, entry in enumerate(entries):
        prefix = f"entries[{index}]"
        if not isinstance(entry, dict):
            error(path, f"{prefix} must be an object")
            continue

        entry_id = entry.get("id")
        if not isinstance(entry_id, str) or re.fullmatch(r"[a-z0-9_]+", entry_id) is None:
            error(path, f"{prefix}.id must be a lowercase registry path")
            continue
        if entry_id in seen:
            error(path, f"duplicate custom enchantment ID '{entry_id}'")
        seen.add(entry_id)

        group = entry.get("group")
        if group not in {"melee", "armor", "bow", "crossbow", "trident", "elytra", "tool", "special"}:
            error(path, f"{prefix}.group is unsupported")
            continue

        status = entry.get("status")
        max_level = entry.get("max_level")
        if status == "needs_definition":
            if group != "special" or max_level != 0 or entry.get("effect") != "needs_definition":
                error(path, f"{prefix} reserved entries must use special/0/needs_definition")
        else:
            if group == "special":
                error(path, f"{prefix} special entries must be marked needs_definition until specified")
            if not is_int(max_level) or not 1 <= max_level <= 5:
                error(path, f"{prefix}.max_level must be an integer from 1 to 5")
            if not isinstance(entry.get("effect"), str) or not entry["effect"]:
                error(path, f"{prefix}.effect must be a non-empty mechanic identifier")
            counts[group] += 1
            for locale, translations in (("es_mx", spanish), ("en_us", english)):
                name_key = f"enchantment.imperio_enchantment_mastery.{entry_id}"
                desc_key = f"{name_key}.desc"
                if name_key not in translations:
                    error(path, f"{locale} is missing translation '{name_key}'")
                if desc_key not in translations:
                    error(path, f"{locale} is missing translation '{desc_key}'")

        if not isinstance(entry.get("name"), str) or not entry["name"].strip():
            error(path, f"{prefix}.name must be non-empty")
        if not isinstance(entry.get("description"), str) or not entry["description"].strip():
            error(path, f"{prefix}.description must be non-empty")
        if not isinstance(entry.get("tradeoff"), bool):
            error(path, f"{prefix}.tradeoff must be boolean")

    expected_groups = {"melee", "armor", "bow", "crossbow", "trident", "elytra", "tool"}
    for group in sorted(expected_groups):
        if counts[group] != 30:
            error(path, f"group '{group}' must contain 30 registered proposals; found {counts[group]}")
    if len(seen) != 215:
        error(path, f"catalogue must contain 215 entries including reserved special names; found {len(seen)}")


def main() -> int:
    json_files: set[Path] = set()
    for base in (ROOT / "src/main/resources", ROOT / "examples"):
        if base.exists():
            json_files.update(base.rglob("*.json"))

    decoded: dict[Path, Any] = {}
    for path in sorted(json_files):
        try:
            with path.open("r", encoding="utf-8") as stream:
                decoded[path] = json.load(stream)
        except (OSError, json.JSONDecodeError) as exc:
            error(path, f"invalid JSON: {exc}")

    tag_paths = [
        path for path in decoded
        if "tags" in path.parts and "items" in path.parts
    ]
    for path in tag_paths:
        validate_item_tag(path, decoded[path])

    tree_paths = [
        path for path in decoded
        if "imperio" in path.parts and "skill_trees" in path.parts
    ]
    for path in tree_paths:
        validate_tree(path, decoded[path])

    enchantment_catalogs = [
        path for path in decoded if path.name == "enchantment_catalog.json"
    ]
    for path in enchantment_catalogs:
        validate_enchantment_catalog(path, decoded[path], decoded)

    if ERRORS:
        print(f"Imperio content validation failed with {len(ERRORS)} error(s):")
        for entry in ERRORS:
            print(f" - {entry}")
        return 1

    print(
        "Imperio content validation passed: "
        f"{len(json_files)} JSON file(s), {len(tag_paths)} item tag file(s), "
        f"{len(tree_paths)} skill tree file(s), {len(enchantment_catalogs)} enchantment catalogue(s)."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
