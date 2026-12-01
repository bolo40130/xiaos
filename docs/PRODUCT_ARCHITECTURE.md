# 产品架构与长篇创作设计

## 产品原则

1. 阅读、导入、分析、创作是同一作品工作区的不同能力。
2. 原文、机器摘要、AI 推演和 AI 生成章节必须有明确来源标记。
3. 长篇记忆必须可检查、可编辑、可回滚，不能让模型无依据地改写事实。
4. 生成采用章节级事务：先规划，再生成，校验后保存；失败不能覆盖已有正文。
5. 默认本地保存。联网模型调用前展示将发送的文本范围。

## 主要模块

- Library：作品、封面、阅读进度、标签、导入来源
- Reader：章节目录、阅读排版、书签、笔记
- Ingest：TXT/EPUB 文件导入、网页地址解析、章节清洗
- Analysis：人物、关系、地点、组织、世界规则、时间线、伏笔抽取
- Story Bible：用户确认的权威设定
- Memory：卷摘要、章摘要、事件记忆、人物状态快照、语义检索
- Planner：卷纲、章节纲、场景目标、冲突和转折
- Writer：章节生成、续写、重写、扩写、润色
- QA：人物一致性、时间线、设定冲突、重复段落检查
- Providers：云端 API 与未来本地模型适配器

## 长篇上下文组装

每次生成只组装与当前章节相关的上下文：

1. 写作指令与输出格式
2. 当前卷纲、当前章纲、场景目标
3. 权威世界观和人物档案
4. 当前时间点的人物状态
5. 最近章节摘要
6. 与当前场景相关的历史事件/伏笔检索
7. 必要的原著参考片段（有权使用时）

不得只依赖“最近 N 章”，也不得把整本十几万字小说无差别拼接进 prompt。

## 记忆分级

- Canon：用户确认的权威设定，最高优先级
- State：随剧情变化的人物状态、物品归属、地点和时间
- Event：已经发生的剧情事实
- Summary：章节和卷的压缩摘要
- Open Loop：未回收伏笔、未解决冲突和待回答问题
- Style Guide：用户授权分析并指定参考的风格特征，以抽象写作规则保存

每条记忆记录来源章节、原文证据范围、置信度、创建方式和更新时间。模型抽取的记忆先进入待确认区，不能自动升级为 Canon。

## 生成与校验事务

1. 生成章节计划
2. 用户确认或修改
3. 组装上下文并生成草稿
4. 执行事实一致性检查
5. 展示冲突及证据，不擅自修复重大剧情
6. 用户保存为正式章节
7. 更新摘要、事件、人物状态和伏笔
8. 新记忆先待确认，再按规则合并

## 数据模型（首版）

- Work(id, title, author, description, genre, status, createdAt, updatedAt)
- Chapter(id, workId, volumeId, index, title, content, sourceType, wordCount, status)
- Volume(id, workId, index, title, outline)
- Character(id, workId, name, aliases, profile, currentState, confidence)
- Relationship(id, workId, fromCharacterId, toCharacterId, type, description)
- WorldRule(id, workId, category, statement, sourceChapterId, confirmed)
- PlotEvent(id, workId, chapterId, timeKey, summary, participants, location)
- Foreshadow(id, workId, plantedChapterId, description, status, resolvedChapterId)
- Memory(id, workId, type, content, sourceChapterId, evidence, confidence, confirmed)
- GenerationJob(id, workId, chapterId, promptVersion, provider, status, createdAt)
- GenerationRevision(id, chapterId, content, note, createdAt)

## 验收标准

- 导入后章节顺序、正文和编码正确
- 断点/失败不会破坏已有作品
- 阅读进度、书签和笔记可持久化
- 人物/设定记忆可查看、编辑和删除
- 续写能引用具体历史章节作为证据
- 冲突检查给出冲突双方和来源，而非只给模糊警告
- 用户可比较、恢复任一生成版本
- 无 API Key 时 App 仍可使用本地书架和阅读器
