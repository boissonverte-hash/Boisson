FROM python:3.11-slim

ENV PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1 \
    TZ=UTC

WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates tzdata \
    && rm -rf /var/lib/apt/lists/*

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY boisson ./boisson
COPY config.yaml ./config.yaml

# The database and the halt file live here — mount a volume so a container
# restart does not lose open-position tracking.
ENV BOISSON_DATA_DIR=/data
VOLUME ["/data"]

RUN useradd --create-home --uid 10001 boisson \
    && mkdir -p /data && chown -R boisson:boisson /data /app
USER boisson

ENTRYPOINT ["python", "-m", "boisson"]
CMD ["run"]
