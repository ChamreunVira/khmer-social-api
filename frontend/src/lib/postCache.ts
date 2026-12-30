import type { CommentResponse } from "../types/comment";
import type { PostResponse } from "../types/post";
import { commentService } from "../service/commentService";
import { postService } from "../service/PostService";

const postsById = new Map<number, PostResponse>();
const commentsByPost = new Map<number, CommentResponse[]>();
const commentRequests = new Map<number, Promise<CommentResponse[]>>();

export const cachePosts = (posts: PostResponse[]) => {
    posts.forEach((post) => {
        postsById.set(post.id, post);
        if (post.comments) commentsByPost.set(post.id, post.comments);
    });
};

export const getCachedPost = async (postId: number): Promise<PostResponse> => {
    const cachedPost = postsById.get(postId);
    if (cachedPost) return cachedPost;

    const response = await postService.getById(postId);
    if (!response.success || !response.data) throw new Error(response.message || "Post not found");
    const post = response.data;
    postsById.set(post.id, post);
    if (post.comments) commentsByPost.set(post.id, post.comments);
    return post;
};

export const getCachedComments = async (
    postId: number,
    initialComments?: CommentResponse[],
    force = false,
): Promise<CommentResponse[]> => {
    if (initialComments && !commentsByPost.has(postId)) {
        commentsByPost.set(postId, initialComments);
    }
    const cachedComments = commentsByPost.get(postId);
    if (!force && cachedComments) return cachedComments;
    const pendingRequest = commentRequests.get(postId);
    if (!force && pendingRequest) return pendingRequest;

    const request = commentService.allComment(postId)
        .then((response) => {
            if (!response.success) throw new Error(response.message || "Unable to load comments");
            const nextComments = response.data ?? [];
            commentsByPost.set(postId, nextComments);
            updateCachedPost(postId, { comments: nextComments });
            return nextComments;
        })
        .finally(() => {
            commentRequests.delete(postId);
        });

    commentRequests.set(postId, request);
    return request;
};

export const updateCachedPost = (postId: number, changes: Partial<PostResponse>) => {
    if (changes.comments) commentsByPost.set(postId, changes.comments);
    const existingPost = postsById.get(postId);
    if (existingPost) {
        postsById.set(postId, { ...existingPost, ...changes });
    }
};

export const removeCachedPost = (postId: number) => {
    postsById.delete(postId);
    commentsByPost.delete(postId);
    commentRequests.delete(postId);
};

export const invalidateComments = (postId: number) => {
    commentsByPost.delete(postId);
};
