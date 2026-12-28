#!/usr/bin/env python3
from __future__ import annotations

import argparse
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path
import re
import sys

TIME_FORMAT = "%Y-%m-%d %H:%M"
TASK_STATES = {"TODO", "DOING", "BLOCKED", "REVIEW", "DONE"}
LOCK_STATES = {"ACTIVE", "RELEASED", "EXPIRED", "HANDOVER"}
REQUIRED_SECTION_KEYWORDS = [
    "任务切片标准",
    "文件占用锁",
    "完成定义",
    "冲突处理协议",
    "自动化守卫",
]


@dataclass
class ValidationIssue:
    level: str
    message: str


def parse_cells(line: str) -> list[str]:
    return [cell.strip() for cell in line.strip().strip("|").split("|")]


def is_separator_row(cells: list[str]) -> bool:
    if not cells:
        return False
    for cell in cells:
        normalized = cell.replace(" ", "")
        if not re.fullmatch(r":?-{3,}:?", normalized):
            return False
    return True


def has_section(lines: list[str], keyword: str) -> bool:
    return any(line.startswith("##") and keyword in line for line in lines)


def extract_section(lines: list[str], keyword: str) -> list[str]:
    for index, line in enumerate(lines):
        if line.startswith("##") and keyword in line:
            end = len(lines)
            for cursor in range(index + 1, len(lines)):
                if lines[cursor].startswith("## "):
                    end = cursor
                    break
            return lines[index:end]
    return []


def find_table(lines: list[str], keyword: str) -> tuple[list[str] | None, list[list[str]], list[ValidationIssue]]:
    issues: list[ValidationIssue] = []
    section_lines = extract_section(lines, keyword)
    if not section_lines:
        issues.append(ValidationIssue("ERROR", f"缺少章节：{keyword}"))
        return None, [], issues

    table_start = -1
    for index, line in enumerate(section_lines):
        if line.strip().startswith("|"):
            table_start = index
            break

    if table_start < 0:
        issues.append(ValidationIssue("ERROR", f"章节“{keyword}”缺少表格"))
        return None, [], issues

    table_lines: list[str] = []
    for line in section_lines[table_start:]:
        if line.strip().startswith("|"):
            table_lines.append(line.strip())
            continue
        if table_lines:
            break

    if len(table_lines) < 2:
        issues.append(ValidationIssue("ERROR", f"章节“{keyword}”表格格式不完整"))
        return None, [], issues

    header = parse_cells(table_lines[0])
    separator = parse_cells(table_lines[1])
    if len(header) != len(separator) or not is_separator_row(separator):
        issues.append(ValidationIssue("ERROR", f"章节“{keyword}”表格分隔行不合法"))
        return header, [], issues

    rows: list[list[str]] = []
    for raw in table_lines[2:]:
        cells = parse_cells(raw)
        if len(cells) == 1 and not cells[0]:
            continue
        if len(cells) != len(header):
            issues.append(ValidationIssue("ERROR", f"章节“{keyword}”存在列数不一致行：{raw}"))
            continue
        rows.append(cells)

    return header, rows, issues


def require_columns(
    section_name: str,
    header: list[str],
    required_columns: list[str],
) -> tuple[dict[str, int], list[ValidationIssue]]:
    issues: list[ValidationIssue] = []
    index_map: dict[str, int] = {}
    for column in required_columns:
        if column not in header:
            issues.append(ValidationIssue("ERROR", f"{section_name}缺少必填列：{column}"))
        else:
            index_map[column] = header.index(column)
    return index_map, issues


def parse_datetime(value: str, field_name: str) -> tuple[datetime | None, ValidationIssue | None]:
    try:
        return datetime.strptime(value, TIME_FORMAT), None
    except ValueError:
        return None, ValidationIssue("ERROR", f"{field_name}时间格式错误：{value}，应为 {TIME_FORMAT}")


def validate_task_board(lines: list[str]) -> list[ValidationIssue]:
    issues: list[ValidationIssue] = []
    header, rows, table_issues = find_table(lines, "任务看板")
    issues.extend(table_issues)
    if header is None:
        return issues

    required_columns = ["Task ID", "状态", "负责人", "目标", "验收标准", "关联文件", "开始时间", "更新时间"]
    index_map, column_issues = require_columns("任务看板", header, required_columns)
    issues.extend(column_issues)
    if column_issues:
        return issues

    for row_number, row in enumerate(rows, start=1):
        for column in required_columns:
            if not row[index_map[column]]:
                issues.append(ValidationIssue("ERROR", f"任务看板第 {row_number} 行字段为空：{column}"))
        state = row[index_map["状态"]]
        if state not in TASK_STATES:
            issues.append(ValidationIssue("ERROR", f"任务看板第 {row_number} 行状态非法：{state}"))
    return issues


def validate_lock_table(lines: list[str], now: datetime) -> list[ValidationIssue]:
    issues: list[ValidationIssue] = []
    header, rows, table_issues = find_table(lines, "文件占用锁")
    issues.extend(table_issues)
    if header is None:
        return issues

    required_columns = [
        "锁ID",
        "文件路径",
        "占用人",
        "原因",
        "开始时间",
        "TTL(分钟)",
        "到期时间",
        "心跳时间",
        "状态",
    ]
    index_map, column_issues = require_columns("文件占用锁", header, required_columns)
    issues.extend(column_issues)
    if column_issues:
        return issues

    for row_number, row in enumerate(rows, start=1):
        state = row[index_map["状态"]]
        if state not in LOCK_STATES:
            issues.append(ValidationIssue("ERROR", f"文件锁第 {row_number} 行状态非法：{state}"))

        ttl_raw = row[index_map["TTL(分钟)"]]
        if not ttl_raw.isdigit() or int(ttl_raw) <= 0:
            issues.append(ValidationIssue("ERROR", f"文件锁第 {row_number} 行 TTL 非法：{ttl_raw}"))

        start_raw = row[index_map["开始时间"]]
        expiry_raw = row[index_map["到期时间"]]
        heartbeat_raw = row[index_map["心跳时间"]]

        _, start_issue = parse_datetime(start_raw, f"文件锁第 {row_number} 行开始时间")
        if start_issue:
            issues.append(start_issue)
        expiry_at, expiry_issue = parse_datetime(expiry_raw, f"文件锁第 {row_number} 行到期时间")
        if expiry_issue:
            issues.append(expiry_issue)
        _, heartbeat_issue = parse_datetime(heartbeat_raw, f"文件锁第 {row_number} 行心跳时间")
        if heartbeat_issue:
            issues.append(heartbeat_issue)

        if state == "ACTIVE" and expiry_at is not None and now >= expiry_at:
            issues.append(ValidationIssue("ERROR", f"文件锁第 {row_number} 行已过期但仍是 ACTIVE：{expiry_raw}"))

    return issues


def validate_dod(lines: list[str]) -> list[ValidationIssue]:
    issues: list[ValidationIssue] = []
    section = "\n".join(extract_section(lines, "完成定义"))
    required_keywords = ["改动文件", "自动化检查", "风险与回滚", "交接留言"]
    if not section:
        issues.append(ValidationIssue("ERROR", "缺少章节：完成定义"))
        return issues
    for keyword in required_keywords:
        if keyword not in section:
            issues.append(ValidationIssue("ERROR", f"DoD 缺少关键项：{keyword}"))
    return issues


def validate_conflict_protocol(lines: list[str]) -> list[ValidationIssue]:
    issues: list[ValidationIssue] = []
    section = "\n".join(extract_section(lines, "冲突处理协议"))
    required_keywords = ["锁冲突", "合并冲突", "决策冲突"]
    if not section:
        issues.append(ValidationIssue("ERROR", "缺少章节：冲突处理协议"))
        return issues
    for keyword in required_keywords:
        if keyword not in section:
            issues.append(ValidationIssue("ERROR", f"冲突处理协议缺少关键项：{keyword}"))
    return issues


def validate_guard_section(lines: list[str]) -> list[ValidationIssue]:
    issues: list[ValidationIssue] = []
    section = "\n".join(extract_section(lines, "自动化守卫"))
    if not section:
        issues.append(ValidationIssue("ERROR", "缺少章节：自动化守卫"))
        return issues
    required_command = "python3 tools/validate_agent_board.py"
    if required_command not in section:
        issues.append(ValidationIssue("ERROR", f"自动化守卫章节缺少命令：{required_command}"))
    return issues


def validate_board(board_path: Path, now: datetime) -> list[ValidationIssue]:
    if not board_path.exists():
        return [ValidationIssue("ERROR", f"文件不存在：{board_path}")]

    content = board_path.read_text(encoding="utf-8")
    lines = content.splitlines()

    issues: list[ValidationIssue] = []

    for keyword in REQUIRED_SECTION_KEYWORDS:
        if not has_section(lines, keyword):
            issues.append(ValidationIssue("ERROR", f"缺少必要章节：{keyword}"))

    issues.extend(validate_task_board(lines))
    issues.extend(validate_lock_table(lines, now))
    issues.extend(validate_dod(lines))
    issues.extend(validate_conflict_protocol(lines))
    issues.extend(validate_guard_section(lines))
    return issues


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="校验多智能体协同留言板结构与关键字段")
    parser.add_argument(
        "--board",
        default="AGENT_MESSAGE_BOARD.md",
        help="留言板文件路径，默认 AGENT_MESSAGE_BOARD.md",
    )
    parser.add_argument(
        "--now",
        default="",
        help=f"覆盖当前时间，格式 {TIME_FORMAT}",
    )
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    board_path = Path(args.board)

    if args.now:
        now, issue = parse_datetime(args.now, "--now")
        if issue:
            print(f"{issue.level}: {issue.message}")
            return 1
        assert now is not None
    else:
        now = datetime.now()

    issues = validate_board(board_path, now)
    errors = [issue for issue in issues if issue.level == "ERROR"]
    warnings = [issue for issue in issues if issue.level == "WARN"]

    for issue in issues:
        print(f"{issue.level}: {issue.message}")

    if errors:
        print(f"校验失败：{len(errors)} 个错误，{len(warnings)} 个警告")
        return 1

    print(f"校验通过：0 个错误，{len(warnings)} 个警告")
    return 0


if __name__ == "__main__":
    sys.exit(main())
