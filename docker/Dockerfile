FROM nginx:alpine

# Install any additional tools if needed
RUN apk add --no-cache curl

# Copy nginx configuration
COPY nginx.conf /etc/nginx/conf.d/default.conf

# Copy the WasmJS app files
COPY wasmjs-app /usr/share/nginx/html

# A development build talks to the test database and must not be served. build-wasmjs.sh makes a production one.
RUN grep -qx production /usr/share/nginx/html/environment.txt \
  || (echo "wasmjs-app is not a production build: run build-wasmjs.sh" && exit 1)

# Ensure proper permissions
RUN chmod -R 755 /usr/share/nginx/html

# Health check
HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD curl -f http://localhost/ || exit 1

# Expose port 80
EXPOSE 80

# Start nginx
CMD ["nginx", "-g", "daemon off;"]