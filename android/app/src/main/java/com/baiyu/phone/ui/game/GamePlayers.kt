package com.baiyu.phone.ui.game

import com.baiyu.phone.data.entity.CharacterEntity
import com.baiyu.phone.domain.NpcCodec

/** 能邀请进游戏的人：全部单聊角色 + 每个角色的 NPC。second 是列表里显示的名字。 */
internal fun gamePlayers(all: List<CharacterEntity>): List<Pair<CharacterEntity, String>> =
    all.filter { !it.isGroup }.map { it to it.name } +
        all.flatMap { owner ->
            NpcCodec.decode(owner.groupMeta).map { n ->
                CharacterEntity(
                    id = n.id, name = n.name, aiPersona = n.persona, avatarPath = n.avatar,
                    updatedAt = owner.updatedAt, createdAt = owner.createdAt
                ) to "${n.name}（NPC · ${owner.name}）"
            }
        }
