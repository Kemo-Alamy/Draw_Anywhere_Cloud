import Hero from "@/components/Hero";
import About from "@/components/About";
import Projects from "@/components/Projects";
import Store from "@/components/Store";
import Contact from "@/components/Contact";
import Footer from "@/components/Footer";

export default function Home() {
  return (
    <main>
      <Hero />
      <Projects />
      <Store />
      <About />
      <Contact />
      <Footer />
    </main>
  );
}
