CREATE TABLE articles (
    id           BIGSERIAL    PRIMARY KEY,
    title        VARCHAR(255) NOT NULL,
    content      TEXT         NOT NULL,
    author       VARCHAR(150) NOT NULL,
    published_at TIMESTAMPTZ  NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE videos (
    id               BIGSERIAL     PRIMARY KEY,
    title            VARCHAR(255)  NOT NULL,
    url              VARCHAR(2048) NOT NULL,
    duration_seconds INTEGER       NOT NULL CHECK (duration_seconds > 0),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE TABLE podcasts (
    id         BIGSERIAL    PRIMARY KEY,
    title      VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE podcast_episodes (
    id               BIGSERIAL     PRIMARY KEY,
    podcast_id       BIGINT        NOT NULL REFERENCES podcasts (id) ON DELETE CASCADE,
    episode_number   INTEGER       NOT NULL CHECK (episode_number > 0),
    title            VARCHAR(255)  NOT NULL,
    audio_url        VARCHAR(2048) NOT NULL,
    duration_seconds INTEGER       NOT NULL CHECK (duration_seconds > 0),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_podcast_episode_number UNIQUE (podcast_id, episode_number)
);

CREATE INDEX idx_articles_published_at ON articles (published_at DESC);
CREATE INDEX idx_podcast_episodes_podcast_id ON podcast_episodes (podcast_id);
