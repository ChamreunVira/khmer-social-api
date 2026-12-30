import { Heart, MessageCircleMore, UserPlus2, UserCheck, Clock, Trash, Share2 } from "lucide-react"
import type React from "react"
import type { PostResponse } from "../types/post";
import { memo, useRef, useState } from "react";
import { postService } from "../service/PostService";
import { toast } from "react-toastify";
import PopupPostComment from "./CommentModal.";
import { friendService } from "../service/friendService";
import { useNavigate } from "react-router-dom";
import PostMediaGallery from "./PostMediaGallery";
import { removeCachedPost, updateCachedPost } from "../lib/postCache";

interface PostCardProps extends PostResponse {
    isFriend?: boolean;
    isPending?: boolean;
    currentUserId?: number;
    onDeleted?: (postId: number) => void;
    onUpdated?: (postId: number, changes: Partial<PostResponse>) => void;
}

const PostCard: React.FC<PostCardProps> = ({ id, profile, title, content, image, images, author, comments, like, likeByMe, createdAt, updatedAt, isFriend, isPending, currentUserId, onDeleted, onUpdated }) => {

    const [isLike, setIsLike] = useState<boolean>(Boolean(likeByMe));
    const [likeCount, setLikeCount] = useState<number>(like ?? 0);
    const [comment, setComment] = useState<boolean>(false);
    const [commentCount, setCommentCount] = useState<number>(comments?.length || 0);
    const likeRequestPending = useRef(false);
    const navigate = useNavigate();

    const handleDeletePost = async (id: number) => {
        try {
            await postService.delete(id);
            removeCachedPost(id);
            toast.success("Post deleted successfully.");
            onDeleted?.(id);
        } catch (e) {
            toast.error("You don't have permission to delete this post.");
            console.log(e);
        }
    }

    const handleLike = async (id: number) => {
        if (likeRequestPending.current) return;
        likeRequestPending.current = true;

        const prevIsLike = isLike;
        const prevLikeCount = likeCount;
        const nextIsLike = !prevIsLike;
        const nextLikeCount = Math.max(0, prevLikeCount + (nextIsLike ? 1 : -1));

        setIsLike(nextIsLike);
        setLikeCount(nextLikeCount);
        const optimisticChanges = { like: nextLikeCount, likeByMe: nextIsLike };
        updateCachedPost(id, optimisticChanges);
        onUpdated?.(id, optimisticChanges);

        try {
            await postService.toggleLike(id);
        } catch (e) {
            setIsLike(prevIsLike);
            setLikeCount(prevLikeCount);
            const revertedChanges = { like: prevLikeCount, likeByMe: prevIsLike };
            updateCachedPost(id, revertedChanges);
            onUpdated?.(id, revertedChanges);
            toast.error("Unable to update like. Please try again.");
            console.log(e);
        } finally {
            likeRequestPending.current = false;
        }
    }

    const handleShare = async () => {
        const shareUrl = `${window.location.origin}/posts/${id}`;
        const shareData = { title: title || "KH Social post", text: content || title, url: shareUrl };
        try {
            if (navigator.share) {
                await navigator.share(shareData);
            } else if (navigator.clipboard) {
                await navigator.clipboard.writeText(shareUrl);
                toast.success("Post link copied to your clipboard.");
            } else {
                window.prompt("Copy this post link", shareUrl);
            }
        } catch (error: unknown) {
            const errorName = typeof error === "object" && error !== null && "name" in error
                ? String((error as { name?: unknown }).name)
                : "";
            if (errorName !== "AbortError") toast.error("Unable to share this post.");
        }
    };

    const handleSendFriendRequest = async (id: number) => {
        try {
            const message = await friendService.sendRequest(id);
            toast.success(message || "Friend request sent successfully.");
        } catch (e: unknown) {
            const requestError = e as {
                response?: { data?: { message?: string } | string };
                message?: string;
            };
            const responseData = requestError?.response?.data;
            const message = typeof responseData === "string"
                ? responseData
                : responseData?.message || requestError?.message;
            toast.error(message || "Could not send friend request");
        }
    }

    const isSelf = currentUserId ? author?.userId === currentUserId : author?.userId === profile?.id;

    return (
        <>
            <div className="w-full flex flex-col *:mb-4 z-0 bg-white border border-zinc-100 hover:shadow-md transition-shadow rounded-md p-6 mb-4">
                <div className="flex items-center justify-between">
                    <div
                        onClick={() => navigate(`/${author?.nickname}`)}
                        className="flex space-x-3 items-center cursor-pointer group"
                    >
                        <div className="w-10 h-10 rounded-full overflow-hidden bg-zinc-200 shrink-0 border border-zinc-100 flex items-center justify-center font-bold text-zinc-600">
                            {author?.profile ? (
                                <img
                                    src={author.profile}
                                    alt={author.username}
                                    loading="lazy"
                                    decoding="async"
                                    className="w-full h-full object-cover group-hover:scale-105 transition-transform"
                                />
                            ) : (
                                author?.username?.[0]?.toUpperCase() || 'U'
                            )}
                        </div>
                        <div className="leading-tight">
                            <h4 className="text-zinc-900 font-semibold text-sm group-hover:underline">{author?.username}</h4>
                            <p className="text-zinc-400 text-xs mt-0.5">{updatedAt ? updatedAt : createdAt}</p>
                        </div>
                    </div>

                    {isSelf ? (
                        <button
                            onClick={() => handleDeletePost(id)}
                            className="rounded-full text-zinc-500 p-1.5 hover:bg-zinc-100 transition-colors"
                            title="Delete Post"
                        >
                            <Trash className="text-rose-500" size={18} />
                        </button>
                    ) : isFriend ? (
                        <span className="px-2.5 py-1 text-xs font-semibold bg-emerald-50 text-emerald-600 rounded-full flex items-center gap-1 border border-emerald-100">
                            <UserCheck className="w-3.5 h-3.5" />
                            <span>Friend</span>
                        </span>
                    ) : isPending ? (
                        <span className="px-2.5 py-1 text-xs font-semibold bg-amber-50 text-amber-600 rounded-full flex items-center gap-1 border border-amber-100">
                            <Clock className="w-3.5 h-3.5" />
                            <span>Pending</span>
                        </span>
                    ) : (
                        <button
                            onClick={() => handleSendFriendRequest(author.userId)}
                            className="px-2.5 py-1 text-xs font-medium text-indigo-600 bg-indigo-50 hover:bg-indigo-100 rounded-xl transition-colors flex items-center gap-1"
                            title="Add Friend"
                        >
                            <UserPlus2 size={15} />
                            <span>Add</span>
                        </button>
                    )}
                </div>
                <div>
                    <h2 className="text-xl font-bold text-zinc-900 mb-1">{title}</h2>
                    <p className="text-zinc-700 text-sm leading-relaxed whitespace-pre-wrap">{content}</p>
                </div>
                <PostMediaGallery postId={id} images={images} image={image} title={title} />
                <div className="flex justify-between items-center pt-2 border-t border-zinc-50">
                    <button
                        onClick={() => handleLike(id)}
                        className={`${isLike ? "text-rose-500 font-semibold" : "text-zinc-600"} hover:text-rose-500 flex items-center gap-1.5 transition-colors text-sm`}>
                        <Heart size={20} className={isLike ? "fill-rose-500" : ""} />
                        <span>{likeCount}</span>
                    </button>
                    <button
                        onClick={() => setComment(true)}
                        className="text-zinc-600 hover:text-indigo-600 flex items-center gap-1.5 transition-colors text-sm">
                        <MessageCircleMore size={20} />
                        <span>{commentCount}</span>
                    </button>
                    {/* <button onClick={() => navigate(`/posts/${id}`)} className="text-zinc-600 hover:text-indigo-600 transition-colors" title="View post details" aria-label="View post details">
                        <ExternalLink size={18} />
                    </button> */}
                    <button onClick={handleShare} className="text-zinc-600 hover:text-indigo-600 transition-colors" title="Share post" aria-label="Share post">
                        <Share2 size={18} />
                    </button>
                </div>
            </div>

            {comment && (
                <PopupPostComment
                    post={{ id, profile, title, content, image, images, author, comments, like: likeCount, likeByMe: isLike, createdAt, updatedAt }}
                    onClose={() => setComment(false)}
                    onCommentsChanged={(nextComments) => {
                        setCommentCount(nextComments.length);
                        const changes = { comments: nextComments };
                        updateCachedPost(id, changes);
                        onUpdated?.(id, changes);
                    }}
                />
            )}
        </>
    )
}

export default memo(PostCard)
