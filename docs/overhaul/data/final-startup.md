# Final measurement: start-up and resource reload

Runs from 2026-12-21, 11:28 to 12:41. Medians (range) of five cold and five warm launches, four reloads each. Raw files in `runs/final/startup-<version>`, protocol in `../01-benchmark.md`.

## 26.2

| Configuration | Cold: launch to title, ms | Warm: launch to title, ms | Resource reload, ms |
|---|---|---|---|
| alone-new-gl | 14381 (14350-14482), n=5 | 13795 (13762-13857), n=5 | 1032 (1027-1079), n=20 |
| alone-old-gl | 14332 (14250-14414), n=5 | 13881 (13685-14027), n=5 | 1049 (1012-1061), n=20 |
| boost-new-gl | 14796 (14770-15040), n=5 | 14248 (14157-14349), n=5 | 1033 (1025-1040), n=20 |
| boost-old-gl | 14987 (14767-15142), n=5 | 14355 (14143-14495), n=5 | 1050 (1017-1062), n=20 |
| jvm-g1-compact | 14942 (14863-15040), n=5 | 14459 (14288-14546), n=5 | 1034 (1026-1040), n=20 |
| jvm-mojang | 15065 (14957-15173), n=5 | 14418 (14312-14478), n=5 | 1033 (1026-1037), n=20 |
| plain-gl | 14238 (14209-14382), n=5 | 13600 (13462-13889), n=5 | 1049 (1011-1060), n=20 |

## 1.21.11

| Configuration | Cold: launch to title, ms | Warm: launch to title, ms | Resource reload, ms |
|---|---|---|---|
| alone-new-gl | 20982 (20767-21256), n=5 | 20490 (20234-20507), n=5 | 1033 (1018-1038), n=20 |
| alone-old-gl | 21084 (20740-21711), n=5 | 20225 (19913-20932), n=5 | 1053 (1038-1059), n=20 |
| boost-new-gl | 21862 (21609-22467), n=5 | 20933 (20834-21066), n=5 | 1031 (1026-1038), n=20 |
| boost-old-gl | 21873 (21704-22576), n=5 | 20978 (20696-22365), n=5 | 1046 (1019-1064), n=20 |
| plain-gl | 20902 (20703-21977), n=5 | 20463 (19797-20792), n=5 | 1049 (1015-1060), n=20 |

## 1.8.9

| Configuration | Cold: launch to title, ms | Warm: launch to title, ms | Resource reload, ms |
|---|---|---|---|
| new | 8777 (8674-9310), n=5 | 8411 (8307-8596), n=5 | 576 (545-592), n=20 |
| old | 8566 (8505-8666), n=5 | 8136 (8035-8429), n=5 | 566 (537-595), n=20 |
| plain | 8514 (8453-8619), n=5 | 8151 (8093-8416), n=5 | 562 (533-605), n=20 |
