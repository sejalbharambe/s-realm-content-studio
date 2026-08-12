import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // This framework indicator describes development route preparation, not an FFmpeg render job.
  // Real render progress is shown only by the explicit Generate Video action on Review.
  devIndicators: false,
};

export default nextConfig;
