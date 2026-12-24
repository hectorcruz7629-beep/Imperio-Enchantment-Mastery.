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
ALLOWED_NODE_KINDS = {"normal", "exclusive", "special"}
ALLOWED_REQUIREMENTS = {
    "node_unlocked", "node_unlocked_any", "boss_defeated", "item", "item_tag", "player_level", "world_flag"
}
ALLOWED_EFFECTS = {
    "unlock_enchantment", "attribute_modifier", "unlock_tree", "ability", "damage_modifier"
}
VANILLA_ENCHANTMENT_MAX = {
    "minecraft:aqua_affinity": 1,
    "minecraft:bane_of_arthropods": 5,
    "minecraft:blast_protection": 4,
    "minecraft:channeling": 1,
    "minecraft:binding_curse": 1,
    "minecraft:vanishing_curse": 1,
    "minecraft:depth_strider": 3,
    "minecraft:efficiency": 5,
    "minecraft:feather_falling": 4,
    "minecraft:fire_aspect": 2,
    "minecraft:fire_protection": 4,
    "minecraft:flame": 1,
    "minecraft:fortune": 3,
    "minecraft:frost_walker": 2,
    "minecraft:impaling": 5,
    "minecraft:infinity": 1,
    "minecraft:knockback": 2,
    "minecraft:looting": 3,
    "minecraft:loyalty": 3,
    "minecraft:luck_of_the_sea": 3,
    "minecraft:lure": 3,
    "minecraft:mending": 1,
    "minecraft:multishot": 1,
    "minecraft:piercing": 4,
    "minecraft:power": 5,
    "minecraft:projectile_protection": 4,
    "minecraft:protection": 4,
    "minecraft:punch": 2,
    "minecraft:quick_charge": 3,
    "minecraft:respiration": 3,
    "minecraft:riptide": 3,
    "minecraft:sharpness": 5,
    "minecraft:silk_touch": 1,
    "minecraft:smite": 5,
    "minecraft:soul_speed": 3,
    "minecraft:sweeping": 3,
    "minecraft:swift_sneak": 3,
    "minecraft:thorns": 3,
    "minecraft:unbreaking": 3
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

        is_tag_reference = isinstance(item_id, str) and item_id.startswith("#") and is_resource_id(item_id[1:])
        if not is_resource_id(item_id) and not is_tag_reference:
            error(path, f"values[{index}] has invalid item/tag ID '{item_id}'")
        if item_id in seen:
            error(path, f"duplicate tag entry '{item_id}'")
        seen.add(item_id)


def validate_materials(path: Path, label: str, materials: Any) -> None:
    if not isinstance(materials, list):
        error(path, f"{label} must be an array")
        return
    for index, material in enumerate(materials):
        prefix = f"{label}[{index}]"
        if not isinstance(material, dict):
            error(path, f"{prefix} must be an object")
            continue
        if not is_resource_id(material.get("item")):
            error(path, f"{prefix}.item must be a resource ID")
        if not is_int(material.get("count")) or material["count"] < 1:
            error(path, f"{prefix}.count must be a positive integer")


def validate_rank_costs(path: Path, prefix: str, node: dict[str, Any],
                        key: str, minimum: int, maximum: int) -> None:
    values = node.get(key, [])
    if not isinstance(values, list):
        error(path, f"{prefix}.{key} must be an array")
        return
    seen: set[int] = set()
    for index, entry in enumerate(values):
        label = f"{prefix}.{key}[{index}]"
        if not isinstance(entry, dict):
            error(path, f"{label} must be an object")
            continue
        level = entry.get("level")
        if not is_int(level) or level < minimum or level > maximum or level in seen:
            error(path, f"{label}.level is duplicate or outside {minimum}-{maximum}")
        elif is_int(level):
            seen.add(level)
        validate_materials(path, f"{label}.materials", entry.get("materials"))


def validate_tree(path: Path, data: Any) -> None:
    if not isinstance(data, dict):
        error(path, "tree root must be an object")
        return

    schema_version = data.get("schema_version")
    if not is_int(schema_version) or schema_version not in {1, 2}:
        error(path, "'schema_version' must be integer 1 or 2")
        return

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
    category = data.get("category")
    if not isinstance(category, str) or not category.strip():
        error(path, "'category' must be a non-empty string; custom datapack categories are supported")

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
        elif schema_version == 1:
            for key in ("mastery_xp", "mastery_level"):
                if not is_int(cost.get(key)) or cost[key] < 0:
                    error(path, f"{prefix}.cost.{key} must be a non-negative integer")
        else:
            validate_materials(path, f"{prefix}.cost.materials", cost.get("materials"))
            enchantment = node.get("enchantment")
            if enchantment is not None:
                if not is_resource_id(enchantment):
                    error(path, f"{prefix}.enchantment must be a resource ID")
                if not is_int(node.get("initial_level")) or node["initial_level"] < 1:
                    error(path, f"{prefix}.initial_level must be a positive integer")
                if not is_int(node.get("max_level")) or node["max_level"] < node.get("initial_level", 1):
                    error(path, f"{prefix}.max_level must be at least initial_level")
                validate_rank_costs(path, prefix, node, "upgrade_costs",
                                    node.get("initial_level", 1) + 1, node.get("max_level", 0))
                validate_rank_costs(path, prefix, node, "application_costs",
                                    node.get("initial_level", 1), node.get("max_level", 0))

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
                elif req.get("type") == "item_tag" and not is_resource_id(req.get("tag")):
                    error(path, f"{prefix}.requirements[{req_index}].tag must be a resource ID")
                elif req.get("type") == "node_unlocked" and not is_resource_id(req.get("node")):
                    error(path, f"{prefix}.requirements[{req_index}].node must be a resource ID")
                elif req.get("type") == "node_unlocked_any":
                    alternatives = req.get("nodes")
                    if not isinstance(alternatives, list) or not alternatives:
                        error(path, f"{prefix}.requirements[{req_index}].nodes must be a non-empty array")
                    elif any(not is_resource_id(node_id) for node_id in alternatives):
                        error(path, f"{prefix}.requirements[{req_index}].nodes must contain resource IDs")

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
                    elif isinstance(effect.get("enchantment"), str) and effect["enchantment"].startswith("minecraft:"):
                        maximum = VANILLA_ENCHANTMENT_MAX.get(effect["enchantment"])
                        if maximum is None:
                            error(path, f"{effect_prefix} references unknown Minecraft 1.20.1 enchantment '{effect['enchantment']}'")
                        elif effect["level"] > maximum:
                            error(path, f"{effect_prefix} requests level {effect['level']} but '{effect['enchantment']}' supports 1-{maximum}")
                elif effect_type == "attribute_modifier":
                    if not is_resource_id(effect.get("attribute")):
                        error(path, f"{effect_prefix}.attribute must be a resource location")
                    amount = effect.get("amount")
                    if not isinstance(amount, (int, float)) or isinstance(amount, bool):
                        error(path, f"{effect_prefix}.amount must be numeric")
                    if effect.get("operation") not in {"add", "multiply_base", "multiply_total"}:
                        error(path, f"{effect_prefix}.operation is unsupported")

    for node_id, node in node_by_id.items():
        for req_index, requirement in enumerate(node.get("requirements", [])):
            if not isinstance(requirement, dict):
                continue
            requirement_type = requirement.get("type")
            if requirement_type == "node_unlocked":
                required_nodes = [requirement.get("node")]
            elif requirement_type == "node_unlocked_any":
                required_nodes = requirement.get("nodes", [])
            else:
                continue
            for required_node in required_nodes:
                if not is_resource_id(required_node) or required_node not in node_by_id:
                    error(
                        path,
                        f"node '{node_id}' requirement[{req_index}] references missing node '{required_node}'",
                    )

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

    branches = data.get("branches", [])
    if not isinstance(branches, list):
        error(path, "'branches' must be an array")
    else:
        seen_branch_ids: set[str] = set()
        for index, branch in enumerate(branches):
            if not isinstance(branch, dict):
                error(path, f"branches[{index}] must be an object")
                continue
            branch_id = branch.get("id")
            root_id = branch.get("root")
            title = branch.get("title")
            if not isinstance(branch_id, str) or not branch_id.strip() or branch_id in seen_branch_ids:
                error(path, f"branches[{index}].id must be a unique non-empty string")
            else:
                seen_branch_ids.add(branch_id)
            if not is_resource_id(root_id) or root_id not in node_by_id:
                error(path, f"branches[{index}].root references a missing node '{root_id}'")
            if not isinstance(title, str) or not title.strip():
                error(path, f"branches[{index}].title must be a translation key")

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



def validate_item_profile(path: Path, data: Any) -> None:
    if not isinstance(data, dict):
        error(path, "item profile root must be an object")
        return

    try:
        data_index = path.parts.index("data")
        namespace = path.parts[data_index + 1]
        profile_index = path.parts.index("item_profiles")
        relative = Path(*path.parts[profile_index + 1:]).with_suffix("")
        expected_id = f"{namespace}:{relative.as_posix()}"
    except (ValueError, IndexError):
        error(path, "profile must be inside data/<namespace>/imperio/item_profiles/")
        return

    if data.get("id") != expected_id:
        error(path, f"'id' must match resource ID '{expected_id}'")
    if not is_resource_id(data.get("tree")):
        error(path, "'tree' must be a namespaced skill-tree resource ID")

    has_matcher = False
    for key in ("items", "item_tags"):
        values = data.get(key, [])
        if not isinstance(values, list):
            error(path, f"'{key}' must be an array")
            continue
        seen: set[str] = set()
        for index, value in enumerate(values):
            if not is_resource_id(value):
                error(path, f"{key}[{index}] must be a namespaced resource ID")
                continue
            if value in seen:
                error(path, f"duplicate {key} entry '{value}'")
            seen.add(value)
            has_matcher = True

    if not has_matcher:
        error(path, "profile must contain at least one item or item_tags entry")
    priority = data.get("priority", 0)
    if not is_int(priority):
        error(path, "'priority' must be an integer")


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

    profile_paths = [
        path for path in decoded
        if "imperio" in path.parts and "item_profiles" in path.parts
    ]
    for path in profile_paths:
        validate_item_profile(path, decoded[path])

    if ERRORS:
        print(f"Imperio content validation failed with {len(ERRORS)} error(s):")
        for entry in ERRORS:
            print(f" - {entry}")
        return 1

    print(
        "Imperio content validation passed: "
        f"{len(json_files)} JSON file(s), {len(tag_paths)} item tag file(s), "
        f"{len(tree_paths)} skill tree file(s)."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
