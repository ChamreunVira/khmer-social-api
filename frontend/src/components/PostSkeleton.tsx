interface PostSkeletonProps {
    count?: number;
}

const PostSkeleton = ({ count = 1 }: PostSkeletonProps) => {
    return (
        <div role="status" aria-label="Loading posts" className="flex flex-col gap-4">
            {Array.from({ length: count }).map((_, index) => (
                <div
                    key={index}
                    className="w-full animate-pulse rounded-md border border-zinc-100 bg-white p-6"
                    aria-hidden="true"
                >
                    <div className="mb-4 flex items-center gap-3">
                        <div className="h-10 w-10 rounded-full bg-zinc-200" />
                        <div className="space-y-2">
                            <div className="h-3 w-32 rounded-full bg-zinc-200" />
                            <div className="h-2.5 w-20 rounded-full bg-zinc-100" />
                        </div>
                    </div>
                    <div className="mb-2 h-4 w-2/3 rounded-full bg-zinc-200" />
                    <div className="mb-4 space-y-2">
                        <div className="h-3 w-full rounded-full bg-zinc-100" />
                        <div className="h-3 w-5/6 rounded-full bg-zinc-100" />
                    </div>
                    <div className="mb-4 h-48 w-full rounded-xl bg-zinc-100" />
                    <div className="flex gap-4 border-t border-zinc-50 pt-2">
                        <div className="h-4 w-12 rounded-full bg-zinc-100" />
                        <div className="h-4 w-12 rounded-full bg-zinc-100" />
                        <div className="h-4 w-12 rounded-full bg-zinc-100" />
                    </div>
                </div>
            ))}
        </div>
    );
};

export default PostSkeleton;
