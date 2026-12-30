import { useContext, useEffect, useMemo, useState } from "react"
import { friendService } from "../service/friendService";
import type { FriendResponse, FriendSenderResponse } from "../types/friend";
import Navbar from "../components/Navbar";
import Sidebar from "../components/Sidebar";
import PostCard from "../components/PostCard.tsx";
import Profile from "../components/Profile";
import { AppContextProvider } from "../context/AppContext";
import PostModelPost from "../components/PostModel.tsx";
import Friends from "../components/Friends.tsx";
import UserProfileModal from "../components/ProfileModal.tsx";
import { useNavigate } from "react-router-dom";
import { RefreshCw, X } from "lucide-react";
import PostSkeleton from "../components/PostSkeleton";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { useInfinitePosts } from "../hooks/useInfinitePosts";
import { useIntersectionObserver } from "../hooks/useIntersectionObserver";

const Home = () => {
    const [friends, setFriends] = useState<FriendResponse[]>([]);
    const [pending, setPending] = useState<FriendSenderResponse[]>([]);
    const [selectedUserId, setSelectedUserId] = useState<number | null>(null);
    const [isFriendsOpen, setIsFriendsOpen] = useState(false);
    const { userProfile, isPostModelOpen, setIsPostModelOpen, searchQuery } = useContext<any>(AppContextProvider);
    const navigate = useNavigate();
    const userProfileId = userProfile?.id;

    const debouncedSearchQuery = useDebouncedValue(searchQuery ?? "", 350);
    const {
        posts,
        isInitialLoading,
        isLoadingMore,
        initialError,
        loadMoreError,
        hasMore,
        loadMore,
        retryInitial,
        retryLoadMore,
        refresh,
        updatePost,
        removePost,
    } = useInfinitePosts(debouncedSearchQuery);

    useEffect(() => {
        if (!userProfileId) return;
        let cancelled = false;

        const loadFriends = async () => {
            try {
                const [friendList, pendingList] = await Promise.all([
                    friendService.getFriends(userProfileId),
                    friendService.getPending(userProfileId)
                ]);
                if (cancelled) return;
                setFriends(friendList || []);
                setPending(pendingList || []);
            } catch (e) {
                console.error("Error loading friend relations:", e);
            }
        };

        void loadFriends();
        return () => {
            cancelled = true;
        };
    }, [userProfileId]);

    const friendUserIds = useMemo(() => new Set(friends.map((friend) => friend.userId)), [friends]);
    const pendingSenderIds = useMemo(() => new Set(pending.map((request) => request.sender.userId)), [pending]);

    const isSearchActive = debouncedSearchQuery.trim().length > 0;

    const loadMoreSentinelRef = useIntersectionObserver<HTMLDivElement>({
        enabled: hasMore && !isInitialLoading && !isLoadingMore && !initialError && !loadMoreError,
        rootMargin: "400px 0px",
        onIntersect: loadMore,
    });

    return (
        <main className="w-full relative">
            <div className="w-full">
                <Navbar onOpenFriends={() => setIsFriendsOpen(true)} />
                <section className="flex justify-center gap-4 lg:gap-6 app-container pt-4 sm:pt-6 pb-10">
                    {/* Left Sidebar - Hidden on Mobile/Tablet */}
                    <aside className="hidden lg:flex w-72 flex-col gap-y-6 sticky top-24 h-fit shrink-0">
                        {/* profile */}
                        <Profile onOpenProfile={(id) => setSelectedUserId(id)} />
                        {/* side bar all item list */}
                        <Sidebar />
                    </aside>

                    {/* Main Content Area */}
                    <div className="flex-1 max-w-4xl w-full mx-auto flex flex-col gap-6">
                        {/* Create Post Widget */}
                        <div className="w-full bg-white rounded-md border border-zinc-100 p-4 space-y-3">
                            <div className="flex items-center gap-3">
                                <img
                                    src={userProfile?.profile}
                                    alt="Profile"
                                    className="w-10 h-10 rounded-full object-cover ring-1 ring-indigo-500 cursor-pointer hover:opacity-90"
                                    onClick={() => navigate(`/${userProfile?.nickname}`)}
                                />
                                <div
                                    onClick={() => setIsPostModelOpen(true)}
                                    className="flex-1 bg-zinc-100 hover:bg-zinc-200/70 transition-colors rounded-full px-4 py-2.5 cursor-pointer text-zinc-500 text-sm font-medium"
                                >
                                    What is on your mind, {userProfile?.username}?
                                </div>
                            </div>
                            <div className="flex justify-between items-center pt-2 border-t border-zinc-50">
                                <button 
                                    onClick={() => setIsPostModelOpen(true)}
                                    className="flex items-center gap-2 px-3 py-1.5 rounded-lg hover:bg-zinc-50 text-zinc-600 text-sm font-medium transition-colors"
                                >
                                    <span className="text-xl">🖼️</span> Photo/Video
                                </button>
                                <button
                                    onClick={() => setIsPostModelOpen(true)}
                                    className="btn px-6 py-1.5 rounded-lg font-medium text-sm transition-all"
                                >
                                    Post
                                </button>
                            </div>
                        </div>

                        {/* Posts Feed */}
                        <div className="flex flex-col gap-4">
                            {isInitialLoading && <PostSkeleton count={3} />}

                            {initialError && !isInitialLoading && (
                                <div role="alert" className="rounded-md border border-rose-100 bg-white px-6 py-12 text-center">
                                    <p className="text-sm font-medium text-rose-600">{initialError}</p>
                                    <button
                                        type="button"
                                        onClick={() => void retryInitial()}
                                        className="mt-4 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-indigo-700"
                                    >
                                        <RefreshCw className="h-4 w-4" />
                                        Try again
                                    </button>
                                </div>
                            )}

                            {!isInitialLoading && !initialError && posts.map((post) => (
                                <PostCard
                                    key={post.id}
                                    profile={userProfile}
                                    id={post.id}
                                    title={post.title}
                                    content={post.content}
                                    image={post.image}
                                    images={post.images}
                                    author={post.author}
                                    comments={post.comments}
                                    like={post.like}
                                    likeByMe={post.likeByMe}
                                    createdAt={post.createdAt}
                                    updatedAt={post.updatedAt}
                                    currentUserId={userProfile?.id}
                                    isFriend={friendUserIds.has(post.author.userId)}
                                    isPending={pendingSenderIds.has(post.author.userId)}
                                    onUpdated={updatePost}
                                    onDeleted={removePost}
                                />
                            ))}

                            {!isInitialLoading && !initialError && posts.length === 0 && (
                                <div className="text-center py-20 bg-white rounded-md border border-zinc-100">
                                    <p className="text-zinc-400 text-sm">
                                        {isSearchActive ? `No posts matching "${debouncedSearchQuery.trim()}"` : "No posts yet. Be the first to post!"}
                                    </p>
                                </div>
                            )}

                            {isLoadingMore && <PostSkeleton count={1} />}

                            {loadMoreError && !isLoadingMore && (
                                <div role="alert" className="rounded-md border border-rose-100 bg-white px-6 py-6 text-center">
                                    <p className="text-sm font-medium text-rose-600">{loadMoreError}</p>
                                    <button
                                        type="button"
                                        onClick={() => void retryLoadMore()}
                                        className="mt-3 inline-flex items-center gap-2 rounded-xl bg-indigo-600 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-indigo-700"
                                    >
                                        <RefreshCw className="h-4 w-4" />
                                        Load again
                                    </button>
                                </div>
                            )}

                            {hasMore && !isInitialLoading && !initialError && !loadMoreError && (
                                <div ref={loadMoreSentinelRef} className="h-10 w-full" aria-hidden="true" />
                            )}

                            {!hasMore && !isInitialLoading && !initialError && posts.length > 0 && (
                                <div className="py-6 text-center text-xs font-medium text-zinc-400">
                                    You're all caught up.
                                </div>
                            )}
                        </div>
                    </div>

                    {/* Right Sidebar - Sponsored & Friends */}
                    <aside className="hidden xl:flex w-100 flex-col gap-y-4 sticky top-24 h-fit shrink-0">
                        {/* Friends Component (Suggestions, Requests, Friends list) */}
                        <Friends onSelectUser={(id) => setSelectedUserId(id)} />

                        {/* Sponsor/Extras */}
                        <div className="bg-zinc-50 rounded-md p-5 border border-zinc-100 text-center">
                            <p className="text-zinc-400 text-xs font-medium mb-2">Sponsored</p>
                            <div className="w-full aspect-video bg-zinc-200 rounded-lg mb-3 overflow-hidden">
                                <img src="../../src/assets/img.png" alt="sponsored" className="w-full h-full object-cover" loading="lazy" />
                            </div>
                            <h3 className="font-semibold text-zinc-800 text-sm">Amazing Product</h3>
                            <p className="text-xs text-zinc-500 mt-1">Check out this incredible thing that will change your life.</p>
                        </div>

                        <div className="text-xs text-zinc-400 text-center pb-4">
                            &copy; 2026 KH SOCIAL. All rights reserved.
                        </div>
                    </aside>
                </section>
            </div>
            {isPostModelOpen && <PostModelPost onPostCreated={() => {
                void refresh();
            }} />}
            {isFriendsOpen && (
                <div
                    className="fixed inset-0 z-50 flex items-end bg-zinc-950/40 xl:hidden sm:items-center sm:justify-center"
                    role="dialog"
                    aria-modal="true"
                    aria-labelledby="friends-drawer-title"
                    onClick={() => setIsFriendsOpen(false)}
                >
                    <div
                        className="max-h-[88dvh] w-full overflow-y-auto rounded-t-2xl bg-zinc-50 p-4 shadow-2xl sm:max-h-[80vh] sm:max-w-lg sm:rounded-2xl"
                        onClick={(event) => event.stopPropagation()}
                    >
                        <div className="mb-4 flex items-center justify-between">
                            <h2 id="friends-drawer-title" className="text-lg font-semibold text-zinc-900">Friends</h2>
                            <button
                                type="button"
                                onClick={() => setIsFriendsOpen(false)}
                                className="rounded-full p-2 text-zinc-500 transition-colors hover:bg-zinc-200 hover:text-zinc-800"
                                aria-label="Close friends"
                            >
                                <X className="h-5 w-5" />
                            </button>
                        </div>
                        <Friends
                            onSelectUser={(id) => {
                                setSelectedUserId(id);
                                setIsFriendsOpen(false);
                            }}
                        />
                    </div>
                </div>
            )}
            {selectedUserId && (
                <UserProfileModal
                    userId={selectedUserId}
                    onClose={() => setSelectedUserId(null)}
                />
            )}
        </main>
    )
}

export default Home
