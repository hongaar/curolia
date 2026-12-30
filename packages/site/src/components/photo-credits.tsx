import type { UnsplashImage } from "../content/unsplash-images";
import { unsplashProfileUrl } from "../content/unsplash-images";
import styles from "../styles/site.module.css";

export function PhotoCredits({ images }: { images: UnsplashImage[] }) {
  const unique = images.filter(
    (img, index, arr) =>
      arr.findIndex((i) => i.credit.username === img.credit.username) === index,
  );

  return (
    <p className={styles.photoCredits}>
      Photos{" "}
      {unique.map((img, i) => (
        <span key={img.credit.username}>
          {i > 0 ? ", " : null}
          <a
            href={unsplashProfileUrl(img.credit)}
            target="_blank"
            rel="noopener noreferrer"
          >
            {img.credit.name}
          </a>
        </span>
      ))}{" "}
      on{" "}
      <a href="https://unsplash.com" target="_blank" rel="noopener noreferrer">
        Unsplash
      </a>
    </p>
  );
}
