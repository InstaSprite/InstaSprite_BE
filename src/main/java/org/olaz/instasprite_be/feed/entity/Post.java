package org.olaz.instasprite_be.feed.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import org.olaz.instasprite_be.member.entity.Member;

@Getter
@Entity
@Table(name = "posts")
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "post_id")
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "member_id")
	private Member member;

	@Column(name = "post_content", columnDefinition = "TEXT")
	private String content;

	@CreatedDate
	@Column(name = "post_uploaded_at")
	private LocalDateTime uploadDate;

	@Enumerated(EnumType.STRING)
	@Column(name = "post_status")
	private PostStatus status;

	@OneToMany(mappedBy = "post")
	private List<Comment> comments = new ArrayList<>();

	@OneToMany(mappedBy = "post")
	private List<PostLike> postLikes = new ArrayList<>();

	@OneToMany(mappedBy = "post")
	private List<Bookmark> bookmarks = new ArrayList<>();

	@OneToMany(mappedBy = "post")
	private List<PostImage> postImages = new ArrayList<>();

	@Column(name = "post_comments_enabled")
	private boolean commentFlag;

	@Builder
	public Post(Member member, String content, boolean commentFlag, PostStatus status) {
		this.member = member;
		this.content = content;
		this.commentFlag = commentFlag;
		this.status = status != null ? status : PostStatus.PUBLISHED;
	}

	public void update(String content, boolean commentFlag) {
		this.content = content;
		this.commentFlag = commentFlag;
	}

	public void publish(String content, boolean commentFlag) {
		this.content = content;
		this.commentFlag = commentFlag;
		this.status = PostStatus.PUBLISHED;
	}

}
