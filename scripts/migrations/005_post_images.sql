CREATE TABLE IF NOT EXISTS post_images (
  id         BIGINT PRIMARY KEY AUTO_INCREMENT,
  post_id    BIGINT       NOT NULL,
  image_url  VARCHAR(512) NOT NULL,
  sort_order INT          NOT NULL DEFAULT 0,
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_post_images_post (post_id, sort_order, id)
);
