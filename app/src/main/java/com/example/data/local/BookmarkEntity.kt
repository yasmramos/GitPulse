package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
  @PrimaryKey val id: Long,
  val name: String,
  val fullName: String,
  val description: String?,
  val htmlUrl: String,
  val stargazersCount: Int,
  val forksCount: Int,
  val language: String?,
  val ownerLogin: String,
  val ownerAvatarUrl: String?
)
