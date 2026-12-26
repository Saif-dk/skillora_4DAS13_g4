import { Component, inject } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';
import { Router, RouterLink } from '@angular/router';

@Component({
  standalone: true,
  imports: [RouterLink],
  template: `
    <div class="landing">
      <header class="landing-nav wrap">
        <a class="brand" routerLink="/"><span class="brand-mark">S</span>skillora</a>
        <nav><a href="#learning">Learning</a><a href="#experience">Experience</a><a href="#community">Community</a></nav>
        <div class="nav-actions">
          <button class="btn btn-quiet" (click)="login()">Log in</button>
          <button class="btn btn-primary" (click)="register()">Get started <span>↗</span></button>
        </div>
      </header>

      <main>
        <section class="hero wrap">
          <div class="hero-copy">
            <div class="eyebrow"><span class="pulse-dot"></span> YOUR NEXT CHAPTER STARTS HERE</div>
            <h1>Make learning<br><em>your superpower.</em></h1>
            <p class="hero-sub">Build real skills, learn from people who do the work, and turn your curiosity into momentum.</p>
            <div class="hero-actions">
              <button class="btn btn-primary btn-lg" (click)="register()">Start learning <span>↗</span></button>
              <a class="text-link" href="#learning">Explore the experience <span>↓</span></a>
            </div>
            <div class="hero-proof">
              <div class="avatar-stack"><span>JD</span><span>MK</span><span>AL</span><span>+</span></div>
              <div><strong>Learn at your own pace</strong><small>Structured paths. Human support.</small></div>
            </div>
          </div>
          <div class="hero-art" aria-label="Abstract learning dashboard illustration">
            <div class="art-orbit orbit-one"></div><div class="art-orbit orbit-two"></div>
            <div class="art-sun"></div>
            <div class="floating-card card-top"><span class="mini-icon">✦</span><div><b>Keep growing</b><small>One lesson at a time</small></div></div>
            <div class="learning-card">
              <div class="learning-card-top"><span>YOUR LEARNING SPACE</span><span class="live-pill">● LIVE</span></div>
              <div class="course-visual"><div class="visual-symbol">✳</div><span>DESIGN<br>THINKING</span></div>
              <div class="learning-card-info"><div><small>CONTINUE LEARNING</small><b>Think beyond the obvious</b></div><span class="round-arrow">↗</span></div>
              <div class="progress-line"><i></i></div>
            </div>
            <div class="floating-card card-bottom"><span class="streak-icon">↗</span><div><b>Progress, not pressure.</b><small>Your journey, your rhythm.</small></div></div>
            <div class="art-caption">A space to turn potential into progress.</div>
          </div>
        </section>

        <section class="trust-strip">
          <div class="wrap trust-inner"><span>LEARN WITH PURPOSE</span><i></i><span>GROW WITH CONFIDENCE</span><i></i><span>MOVE FORWARD</span><i></i><span>STAY CURIOUS</span></div>
        </section>

        <section id="learning" class="section wrap">
          <div class="section-heading"><div><div class="eyebrow">A BETTER WAY TO LEARN</div><h2>Learning that moves<br><em>with you.</em></h2></div><p>Everything you need to go from “I’m interested” to “I can do this.” All in one connected learning space.</p></div>
          <div class="feature-grid">
            <article class="feature-card feature-large"><div class="feature-number">01 / DISCOVER</div><div class="feature-illustration discover-illustration"><span class="disc disc-a">✳</span><span class="disc disc-b">↗</span><span class="disc disc-c">◎</span></div><h3>Find your next skill.</h3><p>Explore courses, follow your interests, and find a path that feels right for where you want to go.</p></article>
            <article class="feature-card"><div class="feature-number">02 / CONNECT</div><div class="feature-illustration connect-illustration"><span>✦</span><span>◌</span><span>✧</span></div><h3>Learn together.</h3><p>Join classes, meet instructors, and exchange ideas with a community that keeps you moving.</p></article>
            <article class="feature-card"><div class="feature-number">03 / GROW</div><div class="feature-illustration grow-illustration"><div class="grow-bars"><i></i><i></i><i></i><i></i><i></i></div><span>↗</span></div><h3>Put knowledge to work.</h3><p>Take assessments, track your learning activity, and build confidence through practice.</p></article>
          </div>
        </section>

        <section id="experience" class="manifesto">
          <div class="wrap manifesto-inner"><div class="eyebrow">MADE FOR WHAT'S NEXT</div><h2>Your goals are unique.<br><em>Your learning should be too.</em></h2><p>Whether you're learning something new, sharing what you know, or helping a community thrive — Skillora gives every role the tools to make it happen.</p><button class="btn btn-light" (click)="register()">Find your starting point <span>↗</span></button></div>
          <div class="manifesto-shape"></div>
        </section>

        <section id="community" class="section wrap final-cta"><div><div class="eyebrow">READY WHEN YOU ARE</div><h2>Small steps.<br><em>Big possibilities.</em></h2></div><div><p>Start with one idea. We'll help you take it further.</p><button class="btn btn-primary btn-lg" (click)="register()">Join Skillora <span>↗</span></button></div></section>
      </main>
      <footer class="landing-footer wrap"><a class="brand" routerLink="/"><span class="brand-mark">S</span>skillora</a><span>Make learning your superpower.</span><small>© {{ year }} Skillora</small></footer>
    </div>
  `
})
export class LandingComponent {
  private auth = inject(AuthService);
  private router = inject(Router);

  year = new Date().getFullYear();

  login(): void {
  void this.router.navigate(['/login']);
}

  register(): void {
    void this.router.navigate(['/register']);
  }
}
